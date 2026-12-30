const api = require('../../lib/api')
const {carView,money} = require('../../lib/trip')

const defaults = {brand:0,model:0,seats:0,gear:0,sort:0,maxPrice:'',available:false}
function groups(cars) {
  const map = new Map([['全部',[]]])
  for (const car of cars) {
    const category = car.groupName || car.seats+'座车'
    if (!map.has(category)) map.set(category,[])
    map.get(category).push(car)
    map.get('全部').push(car)
    car.category = category
  }
  return [...map].map(([title,items])=>{
    const prices = items.filter(c=>c.available).map(c=>c.daily)
    return {title,price:prices.length ? money(Math.min(...prices))+'起' : ''}
  })
}
Page({
  data:{
    loading:true, list:[], keyword:'', category:0, groups:[], filters:defaults,
    titles:{sort:'排序方式',brand:'品牌',more:'筛选车型',gear:'挡位',model:'车型',seats:'座位数'},
    fields:['seats','gear','model'], sheet:'',
    choices:{sort:['推荐排序','价格从低到高','价格从高到低'],gear:['不限','自动挡','手动挡']}
  },
  onLoad(options) {
    const trip = getApp().globalData.trip
    if (!trip) return wx.switchTab({url:'/pages/home/index'})
    let keyword = options.keyword || ''
    try { keyword = decodeURIComponent(keyword) } catch (_) { /* 已解码的搜索词也可能包含百分号 */ }
    this.setData({trip,keyword})
    this.load()
  },
  async load() {
    this.setData({loading:true,error:''})
    const {store,when,destination} = this.data.trip
    try {
      const rows = await api.get('cars',{storeId:store.id,start:when.start,end:when.end,delivery:!!destination})
      this.all = rows.map(carView)
      const choices = {...this.data.choices,
        brand:['全部品牌',...new Set(rows.map(c=>c.brand).filter(Boolean))],
        model:['不限',...new Set(rows.map(c=>c.name))],
        seats:['不限',...new Set(rows.map(c=>c.seats+'座'))]}
      this.setData({choices,groups:groups(this.all),category:0,filters:defaults})
      this.apply()
    } catch(e) { this.setData({error:e.message,list:[]}) }
    finally { this.setData({loading:false}) }
  },
  async onShow() {
    if (!api.token() || !this.data.trip || this.data.trip.customer) return
    try {
      const me = await api.get('me')
      this.setData({qualificationNeeded:!me.qualified})
    } catch(e) { this.setData({qualificationNeeded:false}) }
  },
  verify() { api.go('credentials') },
  search(e) { this.setData({keyword:e.detail.value,category:0}); this.apply() },
  group(e) { this.setData({category:e.currentTarget.dataset.index}); this.apply() },
  show(e) { this.setData({sheet:e.currentTarget.dataset.sheet,draft:{...this.data.filters}}) },
  close() { this.setData({sheet:''}) },
  stop() {},
  option(e) {
    const {field,index} = e.currentTarget.dataset
    this.setData({draft:{...this.data.draft,[field]:index}})
    if (field==='sort' || field==='brand') this.commit()
  },
  limit(e) { this.setData({'draft.maxPrice':e.detail.value}) },
  available() { this.setData({'draft.available':!this.data.draft.available}) },
  resetMore() {
    const {brand,sort} = this.data.filters
    this.setData({draft:{...defaults,brand,sort}})
  },
  clear() {
    this.setData({filters:defaults,keyword:'',category:0})
    this.apply()
  },
  commit() {
    this.setData({filters:this.data.draft,sheet:''})
    this.apply()
  },
  apply() {
    const {filters:f,choices,groups,category,keyword} = this.data
    const query = keyword.toLowerCase().trim()
    const list = (this.all || []).filter(c=>
      (!category || c.category===groups[category].title) &&
      (!query || [c.brand,c.name,c.groupName].join(' ').toLowerCase().includes(query)) &&
      (!f.available || c.available) && (!f.brand || c.brand===choices.brand[f.brand]) &&
      (!f.maxPrice || c.daily<=Number(f.maxPrice)*100) && (!f.model || c.name===choices.model[f.model]) &&
      (!f.seats || c.seats+'座'===choices.seats[f.seats]) && (!f.gear || c.gearbox===3-f.gear))
    if (f.sort) list.sort((a,b)=>Number(b.available)-Number(a.available)||(a.daily-b.daily)*(f.sort===1?1:-1))
    const count = [f.model,f.seats,f.gear,f.maxPrice,f.available].filter(Boolean).length
    if (this.scrollPosition) this.setData({scroll:this.scrollPosition})
    this.setData({list,count,scroll:0})
  },
  scrolled(e) { this.scrollPosition=e.detail.scrollTop },
  choose(e) {
    const car = this.data.list[e.currentTarget.dataset.index]
    if (!car || !car.available) return api.warn('当前时段已售罄，请换车或调整时间')
    getApp().globalData.car = car
    api.go('detail')
  },
  back() { wx.navigateBack() }
})
