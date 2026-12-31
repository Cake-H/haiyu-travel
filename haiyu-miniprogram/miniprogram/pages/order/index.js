const api = require('../../lib/api')
const {states,money,orderView} = require('../../lib/trip')
Page({
  data: { detail:null, loading:true, types:['换车','逾期','车损','事故','库存冲突','其他'],type:0,note:'',busy:false },
  onLoad(options) {
    this.query = {number:decodeURIComponent(options.number || '')}
    if(options.store) this.query.storeId = Number(options.store)
    this.setData({staff:!!options.store})
  },
  onShow() { this.load() },
  onHide() { clearInterval(this.timer) },
  onUnload() { clearInterval(this.timer); this.closed = true },
  async load() {
    clearInterval(this.timer)
    this.setData({loading:true,error:'',detail:null,qr:''})
    try {
      const detail = await api.get(this.data.staff?'work/order':'order',this.query)
      if (this.closed) return
      if (!this.data.staff) {
        const states = await api.get('channel/delivery',this.query).catch(()=>({}))
        detail.delivery = Object.keys(states).map(k=>(k==='SMS'?'短信':'订阅消息')+
          ({SUCCESS:'已送达',FAILED:'发送失败',WAIT:'待渠道确认'}[states[k]]||'待核实')).join(' · ')
      }
      detail.order = orderView(detail.order)
      detail.payment = money(detail.paymentTotal)
      detail.lines = detail.lines.map(l=>({...l,text:money(l.amount)}))
      detail.events = detail.events.map(e=>({...e,label:states[e.status]}))
      this.setData({detail})
      if(detail.order.status===1) {
        const until = Date.now()+detail.order.seconds*1000
        const tick = ()=>{
          const seconds = Math.max(0,Math.ceil((until-Date.now())/1000))
          this.setData({left:seconds?Math.floor(seconds/60)+':'+String(seconds%60).padStart(2,'0'):'已超时，点击刷新'})
          if(!seconds) clearInterval(this.timer)
        }
        this.timer = setInterval(tick,1000)
        tick()
      }
    } catch(e) { this.setData({error:e.message}) }
    finally { this.setData({loading:false}) }
  },
  route(e) {
    api.go(e.currentTarget.dataset.page,'?number='+encodeURIComponent(this.query.number)+
      (this.data.staff?'&store='+this.query.storeId:''))
  },
  async issue() {
    if (this.data.busy) return
    this.setData({busy:true,qr:''})
    try {
      const qr = await api.post('code',this.query)
      this.setData({qr})
    } catch(e) { api.warn(e) }
    finally { this.setData({busy:false}) }
  },
  async checkout() {
    if(this.data.busy || !this.data.detail.paymentEnabled) return
    this.setData({busy:true})
    try {
      const data = await api.post('payment/submit',this.query)
      const request = api.parsePayParams(data)
      await new Promise((resolve,reject)=>wx.requestPayment({
        timeStamp:String(request.timeStamp), nonceStr:request.nonceStr,
        package:request.package || request.packageValue, signType:request.signType, paySign:request.paySign,
        success:resolve,fail:()=>reject(new Error('支付未完成，请刷新核对订单状态'))
      }))
      await api.pollUntil(
        () => api.get(this.data.staff ? 'work/order' : 'order', this.query),
        d => d && d.order && d.order.status !== 1,
        5, 1200
      )
    } catch(e) { api.warn(e) }
    finally { this.setData({busy:false}); this.load() }
  },
  cancel() {
    const reasons = ['行程有变','取还时间需调整','重新选择车型']
    wx.showActionSheet({itemList:reasons,success:({tapIndex})=>{
      wx.showModal({title:'确认取消预订？',content:'未支付订单取消后将释放车辆并退回已使用的优惠券。',success:({confirm})=>{
        if(confirm) this.submit('cancel',{reason:reasons[tapIndex]})
      }})
    }})
  },
  async submit(path,body) {
    if(this.data.busy) return
    this.setData({busy:true})
    try {
      await api.post(path,{...this.query,...body})
      this.setData({note:''})
      await this.load()
    } catch(e) { api.warn(e) }
    finally { this.setData({busy:false}) }
  },
  type(e) { this.setData({type:Number(e.detail.value)}) },
  edit(e) { this.setData({note:e.detail.value}) },
  report() {
    if(!this.data.note.trim()) return api.warn('请填写异常描述')
    this.submit('work/incident',{type:this.data.type+1,note:this.data.note.trim()})
  },
  async navigate() {
    try {
      const stores=await api.get('stores')
      const store=stores.find(s=>s.id===this.data.detail.order.storeId)
      if(!store) throw new Error('当前门店不可用')
      wx.openLocation({latitude:Number(store.latitude),longitude:Number(store.longitude),name:store.name,address:store.address})
    } catch(e) { api.warn(e) }
  },
  call() { wx.makePhoneCall({phoneNumber:this.data.detail.order.phone}) },
  again() { wx.switchTab({url:'/pages/home/index'}) }
})
