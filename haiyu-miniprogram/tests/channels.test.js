const test = require('node:test')
const assert = require('node:assert/strict')
const api = require('../miniprogram/lib/api')
global.getApp=()=>({globalData:{session:1}})
global.wx={getStorageSync:key=>key.endsWith(':expires')?0:'test'}

test('逆地址解析仅发送选点坐标，失败保留用户选择',async()=>{
  const point={latitude:30,longitude:104,name:'一号门',address:'原地址'}
  wx.request=({data,fail})=>{
    assert.deepEqual(data,{latitude:30,longitude:104})
    fail()
  }
  assert.equal((await api.deliveryPoint(point)).address,'原地址 一号门')
  wx.request=({success})=>success({statusCode:200,data:{code:0,data:'核准地址'}})
  assert.equal((await api.deliveryPoint(point)).address,'核准地址 一号门')
})

test('拒绝订阅仍可下单，不向服务端提交微信授权成功',async()=>{
  let page
  global.Page=p=>{page=p}
  require('../miniprogram/pages/confirm/index')
  page.setData=v=>Object.assign(page.data,v)
  Object.assign(page.data,{agreed:true,offer:{quoteId:7,terms:'v1'},trip:{},subscribe:true,notices:{template:'id'}})
  wx.requestSubscribeMessage=({success})=>success({id:'reject'})
  const calls=[]
  wx.request=({url,success})=>{
    calls.push(url.split('/').pop())
    success({statusCode:200,data:{code:0,data:'R1'}})
  }
  wx.redirectTo=({url})=>assert.match(url,/number=R1/)
  await page.book()
  assert.deepEqual(calls,['book'])
})

test('渠道跳转只接收后端确认的目标，不以跳转成功代替签署',async()=>{
  let page
  global.Page=p=>{page=p}
  require('../miniprogram/pages/contract/index')
  page.setData=v=>Object.assign(page.data,v)
  Object.assign(page.data,{order:{status:2},contract:{contractNo:'request-3',status:2}})
  const target={appId:'wx1234567890123456',path:'https://example.invalid'}
  let launched
  wx.request=({url,data,success})=>{
    assert.ok(url.endsWith('channel/launch'))
    assert.equal(data.request,'request-3')
    success({statusCode:200,data:{code:0,data:target}})
  }
  wx.navigateToMiniProgram=opts=>{launched=opts;opts.success()}
  page.launch()
  await new Promise(resolve=>setImmediate(resolve))
  assert.equal(launched,undefined)
  assert.match(page.data.error,/办理入口/)
  target.path='pages/sign/index'
  page.launch()
  await new Promise(resolve=>setImmediate(resolve))
  assert.equal(launched.appId,target.appId)
  assert.equal(launched.path,target.path)
  assert.equal(page.data.contract.status,2)
})
