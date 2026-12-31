const api = require('../../lib/api')
const form = require('../../lib/forms')
const {money, formatLocalTime} = require('../../lib/trip')

Page({
  data: {busy:false,error:'',checks:['','待稽核','已通过','已退回'],deposits:['','待收取','已收取','待退解','已清退','已抵扣','关闭'],
    refunds:['','待审批','已批准','退款中','已退款','失败待重试','已关闭'],states:['','待本人确认','待补退','已结清','已撤销']},
  edit:form.edit,
  photo:form.photo,

  onLoad(options) {
    this.scope=form.query(options)
    this.setData({staff:!!options.store})
    form.run(this,()=>this.load())
  },
  async load() {
    const summary = await api.get('settlement/summary',this.scope)
    const {order} = await api.get(this.scope.storeId?'work/order':'order',this.scope)
    for(const key of ['deposits','charges','refunds']) summary[key].forEach(i=>{i.label=money(i.amount)})
    if (Array.isArray(summary.evidence)) {
      summary.evidence.forEach(e => { e.localTime = formatLocalTime(e.time) })
    }
    const a = summary.amount
    const lines = !a ? [] : [['租赁费用',a.rent],['超时 '+a.hours+' 小时',a.overdue],['油电差 '+a.lost+'%',a.energy],
      ['行驶 '+a.distance+' km',a.mileage],['车损与附加费',a.damage],['应收',a.due],['已收',a.paid]]
    this.setData({summary,order,lines:lines.map(([key,v])=>[key,money(v)]),diff:a?money(Math.abs(a.difference)):''})
  },
  preview(e) {
    wx.showActionSheet({itemList:['左前角','右前角','左后角','右后角','仪表盘','客户签字确认单'],
      success:r=>api.preview(this.scope,'HANDOVER',e.currentTarget.dataset.number,r.tapIndex)})
  },
  pay() {
    form.run(this,async()=>{
      const data = await api.post('payment/submit',{...this.scope,supplement:true})
      const p = api.parsePayParams(data)
      await new Promise((resolve,reject)=>wx.requestPayment({timeStamp:String(p.timeStamp),
        nonceStr:p.nonceStr,package:p.package||p.packageValue,signType:p.signType,paySign:p.paySign,
        success:resolve,fail:()=>reject(new Error('补付未完成，请刷新核对'))}))
      await api.pollUntil(
        () => api.get('settlement/summary', this.scope),
        s => s && s.status !== 2,
        5, 1200
      )
      await this.load()
    })
  },
  submit(e) {
    form.run(this,async()=>{
      const {action,id} = e.currentTarget.dataset
      if (action==='confirm' && !await form.confirm('确认结算','确认本版费用无误？确认后将进入补退或结清流程。')) return
      const body = {...this.scope}
      if(action==='dispute') Object.assign(body,{actionId:id,reason:this.data.reason})
      if(action==='confirm') body.revision=this.data.summary.amount.revision
      if(action==='dispute' && !body.reason) throw new Error('请填写申诉原因')
      await api.post('settlement/'+action,body)
      await this.load()
    })
  }
})
