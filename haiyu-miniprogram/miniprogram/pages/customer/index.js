const api = require('../../lib/api')
const form = require('../../lib/forms')
const {period, dateAfter} = require('../../lib/trip')

Page({
  openCalendar() { this.setData({calendarOpen:true}) },
  closeCalendar() { this.setData({calendarOpen:false}) },
  saveCalendar(e) {
    const {startDate,startTime,endDate,endTime} = e.detail
    this.setData({startDate:startDate,startTime:startTime,endDate,endTime,calendarOpen:false})
  },
  data: {busy:false,error:'',startDate:dateAfter(1),endDate:dateAfter(2),startTime:'10:00',endTime:'10:00'},
  edit:form.edit,
  photo:form.photo,

  onLoad({store}) { this.storeId=Number(store) },
  phone(e) { this.phoneValue=e.detail.value; this.setData({customer:null}) },
  search() {
    form.run(this,async()=>{
      const phone = this.phoneValue
      const customer = await api.post('care/customer',{storeId:this.storeId,phone})
      if (phone===this.phoneValue) this.setData({customer})
    })
  },
  order(e) { api.go('order','?store='+this.storeId+'&number='+encodeURIComponent(e.currentTarget.dataset.no)) },
  book() {
    form.run(this,async()=>{
      const {customer,startDate,startTime,endDate,endTime} = this.data
      const store = (await api.get('stores')).find(s=>s.id===this.storeId)
      if (!store || customer!==this.data.customer) throw new Error('请重新查询客户')
      getApp().globalData.trip = {store,when:period(startDate,startTime,endDate,endTime),
        customer:{phone:customer.mobile,qualified:customer.qualified},destination:null}
      getApp().globalData.assistedPhone = this.phoneValue
      api.go('cars')
    })
  },
  onShow() {
    const state = getApp().globalData
    state.assistedPhone = null
    if (state.trip && state.trip.customer) state.trip = null
  },
  onUnload() {
    const state = getApp().globalData
    state.assistedPhone = null
    if (state.trip && state.trip.customer) state.trip = null
  }
})
