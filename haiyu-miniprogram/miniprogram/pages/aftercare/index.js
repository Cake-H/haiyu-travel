const api = require('../../lib/api')
const form = require('../../lib/forms')
const {money, dateAfter} = require('../../lib/trip')

Page({
  openCalendar() { this.setData({calendarOpen:true}) },
  closeCalendar() { this.setData({calendarOpen:false}) },
  saveCalendar(e) {
    const {startDate,startTime,endDate,endTime} = e.detail
    this.setData({timeDate:startDate,timeTime:startTime,endDate,endTime,calendarOpen:false})
  },
  data: {busy:false,error:'',labels:['','待匹配','待处理','处理中','已处理','已撤销'],
    timeDate:dateAfter(0),timeTime:'10:00',endDate:dateAfter(7),endTime:'18:00',fine:'0',
    ratings:[1,2,3,4,5],scores:[0,1,2,3,4,5,6,7,8,9,10],service:4,vehicle:4,store:4,nps:10},
  edit:form.edit,
  photo:form.photo,

  onLoad(options) { this.scope=form.query(options);this.setData({staff:!!options.store});form.run(this,()=>this.load()) },
  async load() {
    const {order}=await api.get(this.scope.storeId?'work/order':'order',this.scope)
    const rows=await api.get('care/violations',this.scope)
    this.setData({order,rows:rows.map(i=>({...i,amount:money(i.fine),taken:money(i.deduction)}))})
  },
  submit(e) {
    form.run(this,async()=>{
      const d = this.data
      const action=e.currentTarget.dataset.action
      let body
      if(action==='violation') {
        body={time:form.utc(d.timeDate,d.timeTime),deadline:form.utc(d.endDate,d.endTime),
          fine:form.cent(d.fine),location:d.location,note:d.description,photo:d.photo}
      } else if(action==='follow') {
        body={score:Number(d.service)+1,nps:Number(d.nps),note:d.content}
      } else {
        body={content:d.content,tags:d.tags,photo:d.photo,service:Number(d.service)+1,vehicle:Number(d.vehicle)+1,store:Number(d.store)+1}
      }
      await api.post('care/'+action,{...this.scope,...body})
      this.setData(action==='violation'?{photo:null,description:'',location:''}:{submitted:true})
      await this.load()
      api.info('已提交',action==='review'?'评价审核通过后展示。':'记录已保存。')
    })
  }
})
