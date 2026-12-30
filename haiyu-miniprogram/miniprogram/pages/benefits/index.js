const api = require('../../lib/api')
const form = require('../../lib/forms')
const {money} = require('../../lib/trip')

Page({
  data: {busy:false,error:'',tabs:['可领取','未使用','已使用','已过期'],tab:0,items:[]},
  edit:form.edit,
  photo:form.photo,

  onLoad(options) {
    this.load()
    this.campaigns(options.store)
  },
  async campaigns(store) {
    try {
      const stores=await api.get('stores')
      const current=stores.find(s=>s.id===Number(store)) || stores[0]
      if(!current) return
      const campaigns=await api.get('center/campaigns',{storeId:current.id})
      this.setData({campaigns,branch:current.name})
    } catch(e) { api.warn(e) }
  },
  switchTab(e) { if(!this.data.busy) { this.setData({tab:e.currentTarget.dataset.index,items:[]}); this.load() } },
  load() { form.run(this,()=>this.fetch()) },
  async fetch() {
    const tab = this.data.tab
    const result = tab ? await api.send('/promotion/coupon/page',{status:tab,pageNo:1,pageSize:50})
      : await api.send('/promotion/coupon-template/list',{count:50})
    const items = ((tab?result.list:result)||[]).map(item=>({...item,
      threshold:item.usePrice?'满 '+money(item.usePrice)+' 可用':'无门槛',
      label:item.discountPrice?money(item.discountPrice):(item.discountPercent/10)+' 折'}))
    this.setData({items})
  },
  take(e) {
    form.run(this,async()=>{
      await api.send('/promotion/coupon/take',{templateId:e.currentTarget.dataset.id},'POST')
      this.setData({tab:1})
      await this.fetch()
    })
  }
})
