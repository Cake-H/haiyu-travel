const api = require('../../lib/api')
const { states, orderView } = require('../../lib/trip')
Page({
  data: { periods:["不限时间","今日","本周"],range:0,filter:"", states, status:0, list:[], page:1, more:false, loading:false, error:'' },
  onLoad(options) {
    if (options.store) {
      this.setData({store:Number(options.store)})
      wx.setNavigationBarTitle({title:'门店订单'})
    }
  },
  onShow() { this.load(1) },
  onReachBottom() { if (this.data.more && !this.data.loading) this.load(this.data.page + 1) },
  change(e) { this.setData({status:Number(e.currentTarget.dataset.index)}); this.load(1) },
  range(e) { this.setData({range:Number(e.detail.value)});this.retry() },
  input(e) { this.setData({filter:e.detail.value,more:false}) },
  retry() { this.load(1) },
  async load(page) {
    const version = this.version = (this.version || 0)+1
    const {store,status} = this.data
    this.setData({loading:true,error:'',...(page===1?{list:[]}: {})})
    try {
      const criteria = {page,...(status?{status}:{})}
      const rows = store ? await api.post('work/search',{...criteria,storeId:store,filter:this.data.filter,period:[0,1,7][this.data.range]})
        : await api.get('orders',criteria)
      if (version === this.version) this.setData({page,list:this.data.list.concat(rows.map(orderView)),more:rows.length===30})
    } catch(e) { if(version===this.version) this.setData({error:e.message,more:false,list:[]}) }
    finally { if(version===this.version) this.setData({loading:false}) }
  },
  detail(e) { api.go('order','?number='+encodeURIComponent(e.currentTarget.dataset.no)+(this.data.store?'&store='+this.data.store:'')) }
})
