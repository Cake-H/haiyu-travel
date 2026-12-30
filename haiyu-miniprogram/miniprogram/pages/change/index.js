const api = require('../../lib/api')
const form = require('../../lib/forms')
const {money, period} = require('../../lib/trip')

Page({
  openCalendar() { this.setData({calendarOpen:true}) },
  closeCalendar() { this.setData({calendarOpen:false}) },
  saveCalendar(e) {
    const {startDate,startTime,endDate,endTime} = e.detail
    this.version = (this.version || 0) + 1
    this.setData({startDate:startDate,startTime:startTime,endDate,endTime,calendarOpen:false,result:null})
  },
  data: {busy:false,error:'',index:0,states:['','待复核','待补退','已生效','已驳回'],reason:'',actions:[],history:[]},
  edit:form.edit,
  photo:form.photo,

  onLoad(options) {
    this.scope=form.query(options)
    form.run(this,async()=>{
      const {order}=await api.get(this.scope.storeId?'work/order':'order',this.scope)
      const actions=order.status===4?['续租','提前还车']:['调整日期','改为送车','改为到店取车','取消预订']
      const history=await api.get('change/history',this.scope)
      this.setData({staff:!!this.scope.storeId,order,actions,history:history.map(h=>({...h,amount:money(h.difference)})),
        startDate:order.start.slice(0,10),startTime:order.start.slice(11),endDate:order.end.slice(0,10),endTime:order.end.slice(11)})
    })
  },
  refreshHistory() {
    form.run(this, async () => {
      const history = await api.get('change/history', this.scope)
      this.setData({history:history.map(h=>({...h,amount:money(h.difference)}))})
    })
  },
  agreement(e) { api.preview(this.scope,'AGREEMENT',e.currentTarget.dataset.change) },
  payChange(e) {
    form.run(this,async()=>{
      const data=await api.post('payment/submit',{number:this.scope.number,changeRevision:Number(e.currentTarget.dataset.revision),changeNo:e.currentTarget.dataset.change})
      const params=JSON.parse(data)
      await new Promise((resolve,reject)=>wx.requestPayment({
        timeStamp:String(params.timeStamp),nonceStr:params.nonceStr,package:params.package||params.packageValue,
        signType:params.signType,paySign:params.paySign,success:resolve,fail:()=>reject(new Error('请刷新核对支付状态'))
      }))
      api.info('支付结果待确认','请以服务端确认后的变更状态为准。')
    })
  },
  edit(e) { this.version=(this.version||0)+1; this.setData({[e.currentTarget.dataset.key]:e.detail.value,result:null}) },
  locate() {
    wx.chooseLocation({success:async p=>{
      const version=this.version=(this.version||0)+1
      this.setData({destination:null,result:null})
      const destination=await api.deliveryPoint(p)
      if(version===this.version) this.setData({destination})
    }})
  },
  preview() {
    form.run(this,async()=>{
      const {index,startDate,startTime,endDate,endTime,destination,order,reason} = this.data
      const dates=period(startDate,startTime,endDate,endTime)
      const action=(order.status===4?['EXTEND','EARLY']:['DATES','ADDRESS','ADDRESS','CANCEL'])[index]
      if(action==='ADDRESS' && Number(index)===1 && !destination) throw new Error('请选择送车地址')
      if(!reason.trim()) throw new Error('请填写变更原因')
      this.body={...this.scope,action,start:dates.start,end:dates.end,reason,
        destination:action==='ADDRESS' && Number(index)===1?destination:null}
      const version=this.version
      const result=await api.post('change/preview',this.body)
      if(version!==this.version) return
      this.setData({result,total:money(result.total),diff:money(result.difference),penalty:money(result.penalty)})
    })
  },
  submit() {
    form.run(this,async()=>{
      const {revision,difference,status}=this.data.result
      const version=this.version
      const text=status===3?'确认变更后原档期将释放。':'申请将转交复核或补退处理，生效前仍按原订单履约。'
      if(!await form.confirm('确认本次变更',text)) return
      if(version!==this.version) throw new Error('请重新确认变更内容')
      const result=await api.post('change/submit',{...this.body,revision,difference})
      wx.showModal({title:this.data.states[result.status],content:text,showCancel:false,success:()=>wx.navigateBack()})
    })
  }
})
