const api = require('../../lib/api')
const form = require('../../lib/forms')


Page({
  data: {busy:false,error:'',items:[]},
  edit:form.edit,
  photo:form.photo,

  onLoad(options) {
    this.scope = options.store ? {storeId:Number(options.store)} : {}
    form.run(this,()=>this.load())
  },
  async load() {
    this.setData({items:await api.get('center/notices',this.scope)})
  },
  read(e) {
    form.run(this,async()=>{
      const item=this.data.items[e.currentTarget.dataset.index]
      api.info(item.title||'消息',item.content||'')
      if(item.read) return
      await api.post('center/read',{...this.scope,id:item.id})
      await this.load()
    })
  }
})
