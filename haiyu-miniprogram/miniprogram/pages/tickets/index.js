const api = require('../../lib/api')
const form = require('../../lib/forms')


Page({
  data: {busy:false,error:'',list:[],stores:[],index:0,type:0,types:['租车咨询','服务投诉','用车救援'],
    labels:['','待分配','处理中','已升级','已结单'],actions:['','回复','指派','升级','结单'],text:'',answer:''},
  edit:form.edit,
  photo:form.photo,

  onLoad(options) {
    this.scope=form.query(options)
    this.setData({staff:!!options.store,number:this.scope.number})
    form.run(this,()=>this.load())
  },
  async load() {
    const {storeId,number} = this.scope
    if(!storeId) {
      const stores = await api.get('stores')
      const store = number ? (await api.get('order',{number})).order.storeId : null
      this.setData({stores:store?stores.filter(s=>s.id===store):stores})
    }
    const items = await api.get('care/tickets',storeId?{storeId}:{})
    this.setData({list:items.filter(i=>!number||number===i.orderNo)})
  },
  create() {
    form.run(this,async()=>{
      const {stores,index,type,text,photo,number,fromHelp} = this.data
      if(!stores[index] || !text.trim()) throw new Error('请确认门店并描述问题')
      await api.post('care/create',{storeId:stores[index].id,type:Number(type)+1,text,photo,number,fromHelp:!!fromHelp})
      this.setData({text:'',photo:null,fromHelp:false,suggestion:""})
      await this.load()
    })
  },
  async detail(item) {
    const history = await api.get('care/history',{ticketId:item.id,...(this.scope.storeId?{storeId:this.scope.storeId}:{})})
    this.setData({item,history,answer:''})
  },
  open(e) { form.run(this,()=>this.detail(this.data.list[e.currentTarget.dataset.index])) },
  back() { this.setData({item:null}) },
  reply(e) {
    form.run(this,async()=>{
      const {action} = e.currentTarget.dataset
      const {storeId} = this.scope
      const ticketId = this.data.item.id
      let employee
      if (action===2) {
        const staff = await api.get('work/operators',{storeId})
        if (!staff.length) throw new Error('暂无可指派的当班员工')
        const choice = await new Promise(resolve=>wx.showActionSheet({itemList:staff.slice(0,6).map(s=>s.name),
          success:r=>resolve(r.tapIndex),fail:()=>resolve(-1)}))
        if(choice<0) return
        employee = staff[choice].id
      }
      const text=this.data.answer.trim() || (action===1?'':this.data.actions[action])
      if (!text) throw new Error('请填写回复内容')
      await api.post('care/reply',{ticketId,action,employee,storeId,text})
      await this.load()
      const item = this.data.list.find(i=>i.id===ticketId)
      if(item) await this.detail(item)
      else this.back()
    })
  },
  help() {
    const {stores,index,text} = this.data
    if(!text.trim()) {
      api.info('常见问题','取车码在订单详情中生成，有效期 10 分钟。已完成订单可在详情申请发票。退押进度请查看交接凭证与结算。也可填写问题后查询门店知识库。')
      return
    }
    form.run(this,async()=>{
      if(!stores[index]) throw new Error('请先选择门店')
      const answer=await api.post('help/ask',{storeId:stores[index].id,text})
      this.setData({suggestion:answer.text,fromHelp:true})
    })
  }
})
