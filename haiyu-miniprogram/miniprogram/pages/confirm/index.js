const api = require('../../lib/api')
const { money } = require('../../lib/trip')
Page({
  data: { chosen:[], options:[], coupons:[{name:'不使用优惠券'}], selected:0, agreed:false, loading:true, sending:false },
  onLoad() {
    const {trip,car} = getApp().globalData
    if (!trip || !car) return wx.switchTab({url:'/pages/home/index'})
    this.setData({trip,car,options:[],chosen:[]})
    this.init()
    if(!trip.customer) api.get('channel/notices').then(notices=>this.setData({notices})).catch(()=>{})
  },
  onShow() {
    if(this.data.me && !this.data.trip.customer && !this.data.me.qualified) this.init()
  },
  async init() {
    this.seq=(this.seq||0)+1
    const initId = this.initId = (this.initId || 0) + 1
    this.setData({loading:true,error:'',offer:null,agreed:false})
    try {
      const {trip} = this.data
      const [me,coupons,items] = await Promise.all([trip.customer || api.get('me'),trip.customer ? [] : api.get('coupons'),
        api.get('options',{storeId:trip.store.id})])
      if (initId!==this.initId) return
      const chosen = this.data.chosen.filter(id=>items.some(o=>o.id===id))
      const previous = this.data.coupons[this.data.selected]
      const vouchers = [{name:'不使用优惠券'},...coupons]
      const selected = Math.max(0,vouchers.findIndex(c=>c.id===previous.id))
      this.setData({me,initFailed:false,chosen,coupons:vouchers,selected,options:items.map(o=>({
        ...o,checked:chosen.includes(o.id),label:money(o.price)+(o.daily?'/天':'/单')
      }))})
      await this.quote()
    } catch(e) { if (initId===this.initId) this.setData({error:e.message,loading:false,initFailed:true}) }
  },
  reminder(e) { this.setData({[e.currentTarget.dataset.key]:e.detail.value}) },
  async extra(e) {
    const {id,description}=e.currentTarget.dataset
    let text
    try { text=await api.get('channel/description',{type:'EXTRA',storeId:this.data.trip.store.id,item:id}) } catch (_) {}
    api.info('服务详情',text || description || '请向门店咨询服务范围。')
  },
  services(e) {
    if (this.data.sending) return
    const chosen = e.detail.value.map(Number)
    const options = this.data.options.map(o=>({...o,checked:chosen.includes(o.id)}))
    this.setData({chosen,options})
    this.quote()
  },
  showSheet(e) {
    if (!this.data.sending) this.setData({sheet:e.currentTarget.dataset.sheet})
  },
  closeSheet() { this.setData({sheet:''}) },
  stop() {},
  retry() {
    if (this.data.me && !this.data.initFailed) this.quote()
    else this.init()
  },
  contact(e) {
    if (this.data.sending || e.detail.value===this.data.contact) return
    this.seq=(this.seq||0)+1
    this.setData({contact:e.detail.value,offer:null,agreed:false,loading:false})
  },
  contactBlur() {
    if (!this.data.offer && !this.data.loading) this.quote()
  },
  verify() { api.go('credentials') },
  choose(e) {
    this.closeSheet()
    if (this.data.selected===e.currentTarget.dataset.index) return
    this.setData({selected:e.currentTarget.dataset.index})
    this.quote()
  },
  async quote() {
    if (this.data.sending || !this.data.me || this.data.initFailed) return
    const seq = this.seq = (this.seq||0)+1
    const {trip,car,coupons,selected} = this.data
    this.setData({loading:true,error:'',offer:null,agreed:false})
    try {
      if(trip.customer && !getApp().globalData.assistedPhone) throw new Error('请返回门店重新选择客户')
      const offer = await api.post('quote',{storeId:trip.store.id, vehicleId:car.id,
        start:trip.when.start, end:trip.when.end, couponId:coupons[selected].id || null,
        destination:trip.destination,contact:this.data.contact || '',options:this.data.chosen,
        customerPhone:trip.customer?getApp().globalData.assistedPhone:null})
      if(seq!==this.seq) return
      const q = offer.quote
      const fees = q.days.map(d=>[d.date + ' 租金',money(d.price)])
      fees.push(['基础服务费',money(q.service)])
      if (trip.destination || offer.deliveryCent) fees.push(['送车上门',money(offer.deliveryCent)])
      ;(offer.extras||[]).forEach(x=>fees.push([x.name,money(x.amount)]))
      if (q.free) fees.push(['免租优惠',money(-q.free)])
      if (q.coupon) fees.push(['优惠券',money(-q.coupon)])
      this.setData({offer,fees:fees.map(([name,amount],id)=>({name,amount,id})),total:money(offer.payableCent),deposit:money(q.deposit),violation:money(q.violation)})
    } catch(e) { if(seq===this.seq) this.setData({error:e.message}) }
    finally { if(seq===this.seq) this.setData({loading:false}) }
  },
  terms() {
    api.info('预订须知 · v1','请使用本人已核验的实名、手机号及驾驶证。租金按门店当地时间计费，押金另列，到店归还。报价有效期 10 分钟，未付款订单 30 分钟后释放。提交前请核对租期、取车地址和明细。')
  },
  agree(e) { this.setData({agreed:e.detail.value.length>0}) },
  async book() {
    const {sending,offer,agreed} = this.data
    if (!offer || sending) return
    if (this.data.me && !this.data.me.qualified) {
      if (!this.data.trip.customer) this.verify()
      return
    }
    if (!agreed) return api.warn('请先阅读并勾选预订须知')
    this.setData({sending:true,error:''})
    try {
      let subscribe=false
      const template=this.data.notices && this.data.notices.template
      if(template && this.data.subscribe && wx.requestSubscribeMessage) {
        subscribe=await new Promise(resolve=>wx.requestSubscribeMessage({
          tmplIds:[template],success:result=>resolve(result[template]==='accept'),fail:()=>resolve(false)
        }))
      }
      const number = await api.post('book',{quoteId:offer.quoteId,terms:offer.terms})
      if(!this.data.trip.customer && (subscribe || this.data.sms)) {
        const sent=await api.post('channel/send',{number,subscribe,sms:!!this.data.sms}).catch(()=>false)
        if(!sent) wx.showToast({title:'已下单，提醒尚未确认',icon:'none'})
      }
      wx.redirectTo({url:'/pages/order/index?number='+encodeURIComponent(number)+(this.data.trip.customer?'&store='+this.data.trip.store.id:'')})
    } catch(e) { this.setData({error:e.message,sending:false}) }
  }
})
