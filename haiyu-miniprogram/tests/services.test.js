const test = require('node:test')
const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const root = path.resolve(__dirname,'../miniprogram')
const app = require('../miniprogram/app.json')
const forms = require('../miniprogram/lib/forms')
const api = require('../miniprogram/lib/api')
const globalData = {session:0}
const storage = new Map()
global.getApp = ()=>({globalData})
global.wx = {
  getAccountInfoSync:()=>({miniProgram:{appId:'touristappid'}}),
  getStorageSync:k=>storage.get(k),
  setStorageSync:(k,v)=>storage.set(k,v),
  removeStorageSync:k=>storage.delete(k)
}

test('页面事件与路由均有实现',()=>{
  for(const name of app.pages) {
    let page
    global.Page = p=>{page=p}
    const file = path.join(root,name)
    require(file+'.js')
    const view = fs.readFileSync(file+'.wxml','utf8')
    for(const [,handler] of view.matchAll(/(?:bind|catch)[a-z:]+="([a-zA-Z0-9_]+)"/g)) {
      assert.equal(typeof page[handler],'function',name+' '+handler)
    }
    const script = fs.readFileSync(file+'.js','utf8')
    for(const [,target] of (view+script).matchAll(/(?:data-page="|api\.go\(')(\w+)/g)) {
      assert.ok(app.pages.includes('pages/'+target+'/index'),name+' '+target)
    }
  }
})

test('静态小程序请求使用已注册的后端路径与方法',()=>{
  const controllers=path.resolve(root,'../../haiyu-backend/yudao-module-haiyu-mini/src/main/java/cn/iocoder/yudao/module/haiyu/controller/app/mini')
  const routes=new Set()
  for(const filename of fs.readdirSync(controllers).filter(n=>n.endsWith('Controller.java'))) {
    const source=fs.readFileSync(path.join(controllers,filename),'utf8')
    const base=(source.match(/@RequestMapping\("([^"]+)"\)/)||[])[1]||''
    for(const [,method,suffix] of source.matchAll(/@(Get|Post)Mapping\("([^"]+)"\)/g)) {
      const route=method.toLowerCase()+' '+base+suffix
      assert.ok(!routes.has(route),route+' 重复')
      routes.add(route)
    }
  }
  for(const page of app.pages) {
    const js=fs.readFileSync(path.join(root,page+'.js'),'utf8')
    for(const [,method,url] of js.matchAll(/api\.(get|post)\('([^']+)'\s*[,)]/g)) {
      assert.ok(routes.has(method+' /haiyu/mini/'+url),page+' '+url)
    }
  }
})

test('金额用十进制字符串换算，禁止负值和分以下金额',()=>{
  assert.equal(forms.cent('0.29'),29)
  assert.equal(forms.cent('123.4'),12340)
  for(const value of ['-1','1e3','1.234','',NaN]) assert.throws(()=>forms.cent(value))
})

test('切换账号后拒绝旧附件上传回执',async()=>{
  let callback
  wx.uploadFile = o=>{callback=o.success}
  const late=api.upload('test.jpg',{},'fleet/attachment')
  globalData.session++
  callback({data:JSON.stringify({code:0,data:3})})
  await assert.rejects(late,/登录状态/)
})

test('代客开单只把当前客户传给报价服务，优惠券不跨账号使用',async()=>{
  let page
  global.Page = p=>{page=p}
  const file = require.resolve('../miniprogram/pages/confirm/index')
  delete require.cache[file]
  require(file)
  page.setData = v=>Object.assign(page.data,v)
  page.data.trip={store:{id:1},when:{start:'2026-12-21T10:00:00',end:'2026-12-22T10:00:00'},customer:{qualified:true}}
  page.data.car={id:7}
  globalData.assistedPhone='13800000001'
  const paths=[]
  wx.request=({url,data,success})=>{
    paths.push(url.split('/').pop())
    if(url.endsWith('/quote')) {
      assert.equal(data.customerPhone,globalData.assistedPhone)
      assert.equal(data.couponId,null)
      return success({statusCode:200,data:{code:0,data:{quote:{days:[],service:0,deposit:0,violation:0},
        extras:[{name:'座椅',amount:1500}],payableCent:1500,deliveryCent:0}}})
    }
    success({statusCode:200,data:{code:0,data:[]}})
  }
  await page.init()
  assert.deepEqual(paths,['options','quote'])
  assert.equal(page.data.total,'¥15')
})
