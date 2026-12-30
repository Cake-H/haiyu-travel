const api = require('../../lib/api')
const form = require('../../lib/forms')
const {money} = require('../../lib/trip')

Page({
  data: {busy:false,error:'',index:0,type:0,types:['个人','企业'],titles:[],bills:[],status:['','待审核','开票中','已开票','失败','已作废']},
  edit:form.edit,
  photo:form.photo,

  onLoad(options) { this.scope=form.query(options); form.run(this,()=>this.load()) },
  async load() {
    const [{titles},bills,summary] = await Promise.all([api.get('provider/overview'),
      api.get('provider/invoices',this.scope),api.get('settlement/summary',this.scope)])
    this.setData({titles,bills:bills.map(i=>({...i,label:money(i.amount)})),amount:summary.amount?money(summary.amount.due):'—'})
  },
  open(e) { api.preview(this.scope,'INVOICE',e.currentTarget.dataset.number) },
  save() {
    form.run(this,async()=>{
      const {type,name,tax} = this.data
      const id = await api.post('provider/title',{type:Number(type)+1,name,tax})
      await this.load()
      this.setData({index:this.data.titles.findIndex(item=>item.id===id),name:'',tax:''})
    })
  },
  apply() {
    form.run(this,async()=>{
      const {titles,index,bills,amount} = this.data
      if(!await form.confirm('确认开票',titles[index].name+'　'+amount)) return
      await api.post('provider/invoice',{...this.scope,title:titles[index].id,original:bills.length?bills[0].id:null})
      await this.load()
    })
  }
})
