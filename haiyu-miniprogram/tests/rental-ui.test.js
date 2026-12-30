const test = require('node:test')
const assert = require('node:assert/strict')
const {monthGrid,selectDay,validate,shift,wallTime} = require('../miniprogram/lib/calendar')
const api = require('../miniprogram/lib/api')
const draft = {startDate:'2032-02-28',endDate:'2032-03-02',startTime:'10:00',endTime:'10:00'}
const now = new Date(2032,1,27,10)
const event = dataset=>({currentTarget:{dataset}})
let calendar
global.Component = config=>{calendar=config}
require('../miniprogram/components/trip-calendar/index')
function instance(options) {
  const component = {...calendar.methods,data:{...calendar.data,...draft,mode:'rental',...options},
    setData(values) { Object.assign(this.data,values) },
    triggerEvent(name,values) { this.result={name,values} }}
  calendar.lifetimes.attached.call(component)
  return component
}
function load(name) {
  let page
  global.Page = definition=>{page=definition}
  require('../miniprogram/pages/'+name+'/index')
  page.setData = values=>Object.assign(page.data,values)
  return page
}

test('日历按周一排列，正确标出闰年、跨月区间和不可选日期',()=>{
  const grid = monthGrid('2032-02',draft,'2032-02-27','2032-02-27')
  assert.equal(grid.findIndex(d=>d.day===1),6)
  assert.equal(grid.at(-1).day,29)
  assert.equal(grid.at(-1).inside,true)
  assert.equal(grid.find(d=>d.day===26).disabled,true)
  assert.equal(grid.find(d=>d.day===27).today,true)
  assert.equal(shift('2032-12-31',1),'2033-01-01')
  assert.equal(shift('2032-01-01',0,-1),'2031-12-01')
})

test('点选起止日期、反选重置、锁定取车日',()=>{
  const first=selectDay(draft,'start','2032-03-30',false)
  assert.equal(first.draft.endDate,'')
  assert.equal(first.active,'end')
  const earlier=selectDay(first.draft,first.active,'2032-03-29',false)
  assert.equal(earlier.draft.startDate,'2032-03-29')
  const end=selectDay(earlier.draft,'end','2032-04-02',false)
  assert.equal(validate(end.draft,true,false,now).when.days,4)
  const locked=instance({locked:true})
  locked.pick(event({day:'2032-02-26'}))
  assert.deepEqual(locked.data.draft,draft)
  locked.focusPart(event({part:'start',clock:true}))
  assert.equal(locked.data.active,'end')
})

test('同日租期需分清时刻，拒绝已过取车时间和超过 366 天的租期',()=>{
  const same={...draft,endDate:draft.startDate}
  assert.ok(validate(same,true,false,now).message)
  assert.equal(validate({...same,endTime:'10:01'},true,false,now).when.days,1)
  assert.ok(validate({...draft,startDate:'2032-02-27'},true,false,now).message)
  assert.ok(validate({...draft,endDate:shift(draft.startDate,367)},true,false,now).message)
  assert.equal(validate({...draft,endDate:shift(draft.startDate,366)},true,false,now).when.days,366)
  const utc=new Date('2032-02-28T02:10:00Z')
  assert.equal(wallTime(utc,'Asia/Shanghai'),'2032-02-28T10:10:00')
  assert.ok(validate(draft,true,false,utc,'Asia/Shanghai').message)
  assert.ok(validate(draft,true,true,utc,'Asia/Shanghai').when)
})

test('打开还车端、跨月改时刻、取消不写回，确认后仅提交最终租期',()=>{
  const cal=instance({initialPart:'end'})
  assert.equal(cal.data.month,'2032-03')
  cal.focusPart(event({part:'end',clock:true}))
  cal.setClock(event({unit:'minute',value:'05'}))
  cal.done()
  assert.equal(cal.result,undefined)
  cal.done()
  assert.equal(cal.result.name,'confirm')
  assert.equal(cal.result.values.when.end,'2032-03-02T10:05:00')
  const other=instance()
  other.span(event({days:7}))
  assert.equal(other.data.month,'2032-03')
  assert.equal(other.data.days,7)
  other.close()
  assert.equal(other.result.name,'close')
  assert.equal(other.result.values,undefined)
  assert.equal(other.data.endDate,draft.endDate)
})

test('分类、可租、价格、挡位、品牌、搜索词和清空筛选联动',async()=>{
  const page=load('cars')
  page.setData({trip:{store:{id:1},when:{}}})
  const car={brand:'海域',name:'旅行',groupName:'SUV',available:true,daily:36000,gearbox:2,seats:5,deposit:200000}
  api.get=async()=>[car,{...car,name:'旗舰',available:false,daily:10000},{...car,groupName:'轿车',brand:'远航',daily:22000}]
  await page.load()
  assert.equal(page.data.groups[1].price,'¥360起')
  page.group(event({index:1}))
  assert.equal(page.data.list.length,2)
  page.show(event({sheet:'more'}))
  Object.assign(page.data.draft,{available:true,brand:1,maxPrice:'360',gear:1})
  page.commit()
  assert.deepEqual(page.data.list.map(c=>c.name),['旅行'])
  page.search({detail:{value:'远航'}})
  assert.equal(page.data.list.length,0)
  page.clear()
  assert.equal(page.data.list.length,3)
})

test('更改联系人后旧报价不能写回，未更改时保留同意状态，服务端金额分开展示',async()=>{
  const page=load('confirm')
  page.setData({me:{qualified:true},trip:{store:{id:1},when:{}},car:{id:1}})
  const pending=[]
  api.post=()=>new Promise(resolve=>pending.push(resolve))
  const first=page.quote()
  page.contact({detail:{value:'测试'}})
  const second=page.quote()
  const offer={quote:{days:[{date:'2032-02-28',price:12345}],service:100,deposit:50000,violation:20000},payableCent:12445}
  pending[1](offer)
  await second
  pending[0]({...offer,payableCent:1})
  await first
  assert.equal(page.data.total,'¥124.45')
  assert.equal(page.data.deposit,'¥500')
  assert.equal(page.data.violation,'¥200')
  assert.equal(page.data.fees[0].amount,'¥123.45')
  page.agree({detail:{value:['ok']}})
  page.contactBlur()
  assert.equal(page.data.agreed,true)
  assert.equal(pending.length,2)
  page.contact({detail:{value:'调整'}})
  assert.equal(page.data.agreed,false)
  assert.equal(page.data.offer,null)
})
