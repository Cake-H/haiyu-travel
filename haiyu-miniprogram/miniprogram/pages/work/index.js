const api = require('../../lib/api')
Page({
  data:{branches:[],index:0,tab:0,tasks:[],cars:[],fleet:false,loading:true,
    labels:['','到店取车','送车上门','到店还车','上门收车'],status:['','待派单','待接单','执行中'],
    vehicleStatus:['','可用','租赁中','整备','维修','调拨中','报废']},
  onShow() { this.refresh() },
  async refresh() {
    this.seq = (this.seq||0)+1
    this.setData({loading:true,error:'',branches:[],tasks:[],cars:[],queue:[],assigning:null})
    try {
      const me = await api.get('me')
      if (!me.branches.length) throw new Error('当前账号没有店铺管理权限')
      const index = Math.max(0,me.branches.findIndex(b=>b.id===this.current))
      this.setData({branches:me.branches,index,fleet:me.fleet,dispatcher:me.dispatcher,tab:me.fleet?this.data.tab:0})
      await this.load()
    } catch(e){this.setData({loading:false,error:e.message})}
  },
  async load() {
    const {branches,index,tab} = this.data
    const storeId = this.current = branches[index].id
    const id = this.seq = (this.seq||0)+1
    this.setData({loading:true,error:'',tasks:[],cars:[],queue:[]})
    try {
      const rows = await api.get(tab?'work/vehicles':'work/tasks',{storeId})
      const queue = tab?[]:await api.get('center/queue',{storeId})
      if (this.seq===id) this.setData(tab?{cars:rows}:{tasks:rows,queue})
    } catch(e) { if(this.seq===id)this.setData({error:e.message,branches:[]}) }
    finally { if(this.seq===id)this.setData({loading:false}) }
  },
  change(e) { this.setData({index:Number(e.detail.value)}); this.load() },
  tab(e) { this.setData({tab:Number(e.currentTarget.dataset.id)}); this.load() },
  route(e) {
    const {page,id} = e.currentTarget.dataset
    api.go(page,'?store='+this.current+(id?'&vehicle='+id:''))
  },
  orders() { api.go('orders','?store='+this.current) },
  inspect(e) {
    const task = this.data.tasks[e.currentTarget.dataset.index]
    api.go('handover','?store='+this.current+'&task='+task.id+'&number='+encodeURIComponent(task.number))
  },
  async assign(e) {
    const task = this.data.tasks[e.currentTarget.dataset.index]
    const storeId = this.current
    try {
      const operators = await api.get('work/operators',{storeId})
      if (!operators.length) return api.warn('当前没有可派单的在岗员工')
      if (this.current !== storeId) return
      this.setData({assigning:{task,storeId,operators}})
    } catch(e) { api.warn(e) }
  },
  hideAssign() { this.setData({assigning:null}) },
  async pick(e) {
    if(this.data.busy) return
    const {task,storeId} = this.data.assigning
    this.setData({busy:true,assigning:null})
    try {
      await api.post('work/assign',{storeId,taskId:task.id,previous:task.assignee || null,
        employee:e.currentTarget.dataset.id})
      await this.load()
    } catch(e) { api.warn(e); this.refresh() }
    finally { this.setData({busy:false}) }
  },
  open(e) { api.go('order','?store='+this.current+'&number='+encodeURIComponent(e.currentTarget.dataset.no)) },
  async accept(e) {
    if(this.data.busy) return
    this.setData({busy:true})
    try {
      await api.post('work/accept',{storeId:this.current, taskId:e.currentTarget.dataset.id})
      await this.load()
    } catch(e) { api.warn(e); this.refresh() }
    finally { this.setData({busy:false}) }
  }
})
