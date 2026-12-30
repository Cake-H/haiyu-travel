const test = require('node:test')
const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const root = path.resolve(__dirname, '../miniprogram')
const trip = require('../miniprogram/lib/trip')
const api = require('../miniprogram/lib/api')
const config = require('../miniprogram/config')
const state = {session:0}
let token = ''
global.getApp = () => ({globalData:state})
global.wx = {
  getStorageSync: () => token,
  setStorageSync: (_,value) => {token=value},
  removeStorageSync: () => {token=''}
}

test('日期跨年，足日与超时显示，费用精确到分',()=>{
  const period = end=>trip.period('2026-12-31','10:00','2027-01-01',end)
  assert.equal(period('10:00').days,1)
  assert.equal(period('10:01').days,2)
  assert.equal(period('10:00').from,'12月31日 10:00')
  assert.equal(trip.money(-9),'-¥0.09')
  assert.equal(trip.money(120099),'¥1200.99')
  assert.equal(trip.money(110000),'¥1100')
})

test('所有页面已注册，店铺管理入口只出现在个人页',()=>{
  const app = require('../miniprogram/app.json')
  const entries = []
  for(const name of app.pages) {
    for(const ext of ['.json','.js','.wxml']) assert.ok(fs.existsSync(path.join(root,name+ext)))
    const template = fs.readFileSync(path.join(root,name+'.wxml'),'utf8')
    if(template.includes('店铺管理')) entries.push(name)
  }
  assert.deepEqual(entries,['pages/profile/index'])
  assert.equal(app.tabBar.list[1].text,'个人')
})

test('个人页重查授权，撤权或请求失败后清空旧门店',async()=>{
  let page
  global.Page = definition=>{page=definition}
  require('../miniprogram/pages/profile/index')
  page.setData = values=>Object.assign(page.data,values)
  let branches = [{id:12}]
  token = 'test-member'
  wx.request = ({url,header,success})=>{
    assert.equal(header['tenant-id'],config.tenant)
    assert.equal(header.Authorization,'Bearer test-member')
    success({statusCode:200,data:{code:0,data:url.endsWith('/me')?{branches}:[]}})
  }
  await page.refresh()
  assert.equal(page.data.me.branches.length,1)
  branches = []
  await page.refresh()
  assert.equal(page.data.me.branches.length,0)
  wx.request = ({fail})=>fail()
  await page.refresh()
  assert.equal(page.data.me,null)
})

test('过期令牌清空行程，晚到响应不能覆盖新会话',async()=>{
  let next
  token = 'test-member'
  state.trip = {destination:'test'}
  wx.request = ({success})=>{next=success}
  const late = api.get('me')
  const first = next
  const expired = api.get('orders')
  next({statusCode:200,data:{code:401}})
  await assert.rejects(expired,/过期/)
  assert.equal(token,'')
  assert.equal(state.trip,null)
  first({statusCode:200,data:{code:0,data:{branches:[1]}}})
  await assert.rejects(late,/变化/)
})
