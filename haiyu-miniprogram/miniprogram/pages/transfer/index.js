const api = require('../../lib/api')
const form = require('../../lib/forms')
const {dateAfter} = require('../../lib/trip')

Page({
  openCalendar() { this.setData({calendarOpen:true}) },
  closeCalendar() { this.setData({calendarOpen:false}) },
  saveCalendar(e) {
    const {startDate,startTime,endDate,endTime} = e.detail
    this.setData({startDate:startDate,startTime:startTime,endDate,endTime,calendarOpen:false})
  },
  data: {busy:false,error:'',items:[],stores:[],dest:0,startDate:dateAfter(0),startTime:'12:00',
    endDate:dateAfter(1),endTime:'12:00',status:['','待审批','待出库','在途']},
  edit:form.edit,
  photo:form.photo,

  onLoad(options) {
    this.setData({storeId:Number(options.store),vehicleId:Number(options.vehicle||0)})
    form.run(this,()=>this.load())
  },
  async load() {
    const {storeId} = this.data
    const stores = await api.get('stores')
    const items = await api.get('fleet/pending',{storeId})
    const name = id=>(stores.find(s=>s.id===id)||{}).name || id
    this.setData({stores:stores.filter(s=>s.id!==storeId),
      items:items.map(i=>({...i,route:name(i.source)+' → '+name(i.destination)}))})
  },
  apply() {
    form.run(this,async()=>{
      const {storeId,vehicleId,stores,dest,startDate,startTime,endDate,endTime,reason} = this.data
      if(!reason || !stores[dest]) throw new Error('请确认目标门店并填写原因')
      await api.post('fleet/apply',{storeId,vehicleId,destination:stores[dest].id,reason,
        start:form.utc(startDate,startTime),end:form.utc(endDate,endTime)})
      this.setData({vehicleId:0})
      await this.load()
    })
  },
  decide(e) {
    form.run(this,async()=>{
      const {id,next} = e.currentTarget.dataset
      if(!await form.confirm('确认调拨操作',['','','批准本次调拨','车辆出库，锁定库存','确认车辆已到店并入库','拒绝本次调拨'][next])) return
      await api.post('fleet/process',{storeId:this.data.storeId,transferId:id,next})
      await this.load()
    })
  }
})
