const api = require('../../lib/api')
const { dateAfter, period, carView } = require('../../lib/trip')
const {summary,validate} = require('../../lib/calendar')
const day = dateAfter(1)
const end = dateAfter(3)
Page({
  data: {
    parts:summary({startDate:day,endDate:end,startTime:'10:00',endTime:'10:00'}),
    keyword:'', featured:[], visibleStores:[],
    stores: [], store: null, today: dateAfter(0), startDate: day, endDate: end,
    startTime: '10:00', endTime: '10:00', when: period(day, '10:00', end, '10:00'),
    delivery: false, point: null, sheet: '', error: '', loading: true
  },
  onLoad() {
    const menu = wx.getMenuButtonBoundingClientRect()
    this.setData({ top: menu.top, height: menu.height + 8 })
    this.load()
  },
  onShow() {
    const bar = this.getTabBar()
    if (bar) bar.setData({ active: 0 })
    const state = getApp().globalData
    if (this.session !== state.session) {
      this.pointVersion = (this.pointVersion || 0) + 1
      const wasDelivery = this.data.delivery
      this.setData({ point: null, extra: '', delivery: false })
      this.session = state.session
      if (wasDelivery) this.featured()
    }
    if (this.data.startDate < dateAfter(0)) {
      const next = {startDate:dateAfter(1),endDate:dateAfter(3),startTime:'10:00',endTime:'10:00'}
      this.setData({...next,parts:summary(next),when:period(next.startDate,next.startTime,next.endDate,next.endTime)})
      this.featured()
    }
  },
  async load() {
    this.setData({ loading: true, error: '' })
    try {
      await getApp().sessionReady
      const stores = await api.get('stores')
      this.setData({ stores, visibleStores:stores, store: stores[0] || null, error: stores.length ? '' : '暂无营业门店，点此刷新' })
      this.featured()
    } catch (e) { this.setData({ error: e.message }) }
    finally { this.setData({ loading: false }) }
  },
  open(e) {
    const bar = this.getTabBar()
    if (bar) bar.setData({ hidden: true })
    this.setData({calendarPart:e.currentTarget.dataset.part || 'start',sheet:e.currentTarget.dataset.sheet,visibleStores:this.data.stores,storeQuery:''})
  },
  findStore(e) {
    const storeQuery = e.detail.value
    const visibleStores = this.data.stores.filter(s=>[s.name,s.address,s.city].join(' ').toLowerCase().includes(storeQuery.trim().toLowerCase()))
    this.setData({storeQuery,visibleStores})
  },
  async featured() {
    const {store,when,delivery} = this.data
    const id = this.requestId = (this.requestId || 0)+1
    this.setData({featured:[]})
    if (!store) return
    try {
      const cars = await api.get('cars',{storeId:store.id,start:when.start,end:when.end,delivery})
      if (id===this.requestId) this.setData({featured:cars.filter(c=>c.available).slice(0,6).map(carView)})
    } catch (_) { /* 查询页会显示完整的库存请求结果 */ }
  },
  keyword(e) { this.setData({keyword:e.detail.value}) },
  stop() {},
  close() {
    this.setData({ sheet: '' })
    const bar = this.getTabBar()
    if (bar) bar.setData({ hidden: false })
  },
  nearby() {
    wx.getLocation({type:'gcj02',success:p=>{
      const rad = n => n*Math.PI/180
      const stores = this.data.stores.map(s=>{
        const d = Math.sin(rad(s.latitude-p.latitude)/2)**2 +
          Math.cos(rad(p.latitude))*Math.cos(rad(s.latitude))*Math.sin(rad(s.longitude-p.longitude)/2)**2
        const km=12742*Math.asin(Math.sqrt(Math.min(1,d)))
        return {...s,km,distance:'约 '+km.toFixed(1)+' km'}
      }).sort((a,b)=>a.km-b.km)
      this.setData({stores})
      this.findStore({detail:{value:this.data.storeQuery}})
    },fail:()=>api.warn('定位不可用，可手动选择门店')})
  },
  select(e) {
    this.pointVersion = (this.pointVersion || 0)+1
    this.setData({ store: this.data.visibleStores[e.currentTarget.dataset.index], point: null, delivery: false, extra: '' })
    this.close()
    this.featured()
  },
  save(e) {
    this.setData({...e.detail,parts:summary(e.detail)})
    this.close()
    this.featured()
  },
  changeMode(e) {
    const delivery = e.currentTarget.dataset.mode==='delivery'
    if (delivery === this.data.delivery) return
    if (delivery && !(this.data.store && this.data.store.delivery)) return api.warn('该门店暂不提供送车服务')
    this.pointVersion = (this.pointVersion || 0)+1
    this.setData({delivery,point:null,extra:''})
    this.featured()
    if (delivery) this.locate()
  },
  locate() {
    wx.chooseLocation({
      success: async p => {
        const version=this.pointVersion=(this.pointVersion||0)+1
        const point=await api.deliveryPoint(p)
        if(version===this.pointVersion) this.setData({point})
      },
      fail: () => api.warn('请选定送车位置，或切换为到店自取')
    })
  },
  input(e) { this.setData({ extra: e.detail.value }) },
  search(e) {
    const { store, when, delivery, point, extra } = this.data
    if (!store) return this.load()
    const {message} = validate(this.data,true,false,new Date(),store.zone)
    if (message) {
      this.open({currentTarget:{dataset:{sheet:'dates'}}})
      return
    }
    if (delivery && !point) return this.locate()
    const destination = delivery ? { ...point, address: [point.address, extra].filter(Boolean).join(' ') } : null
    getApp().globalData.trip = { store, when, destination }
    const {car:id,all} = e && e.currentTarget ? e.currentTarget.dataset : {}
    const car = this.data.featured.find(c=>c.id===id)
    if (car) {
      getApp().globalData.car = car
      return api.go('detail')
    }
    api.go('cars','?keyword='+encodeURIComponent(all ? '' : this.data.keyword.trim()))
  },
  verify() { if (api.ensure()) api.go('credentials') },
  support() { if (api.ensure()) api.go('tickets') },
  international() { api.info('国际租车','首期开放国内同店取还，暂不提供境外或异地还车服务。') },
  credit() { api.info('押金说明','租车押金与违章押金分别列示。待付款订单可申请信用评估，实际押金请查看费用明细。') },
  benefit() {
    if (api.ensure()) api.go('benefits',this.data.store?'?store='+this.data.store.id:'')
  }
})
