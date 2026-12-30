const api = require('../../lib/api')
const form = require('../../lib/forms')


Page({
  data: {busy:false,error:'',labels:['整备验收','故障上报','钥匙领还'],tab:0,faultStates:["","待处理","维修中","已恢复","已关闭"],deposit:'0',
    checks:[],categories:['发动机','轮胎','电气','车身','其他'],category:0,suspend:false,notes:''},
  edit:form.edit,
  photo:form.photo,

  onLoad({store,vehicle}) {
    this.scope = {storeId:Number(store),vehicleId:Number(vehicle)}
    form.run(this,()=>this.load())
    this.nonce = String(Date.now())+'-'+Math.random().toString(36).slice(2)
  },
  tab(e) { this.setData({tab:e.currentTarget.dataset.index,error:''}) },
  async load() { this.setData({faults:await api.get('fleet/faults',this.scope)}) },
  lookup(e) {
    form.run(this,async()=>{
      const message=await api.get('channel/vehicle',{...this.scope,type:e.currentTarget.dataset.type})
      api.info('车辆服务',message)
    })
  },
  maintain(e) {
    form.run(this,async()=>{
      await api.post('fleet/maintain',{...this.scope,id:e.currentTarget.dataset.id})
      await this.load()
    })
  },
  register() {
    form.run(this,async()=>{
      const {tab,category,suspend,notes,checks,photo} = this.data
      if (!notes.trim() || !photo) throw new Error('请填写说明并上传照片')
      if (!tab && checks.length!==3) throw new Error('请逐项检查后确认')
      const categoryCode = tab ? ['ENGINE','TIRE','ELECTRIC','BODY','OTHER'][category] : 'SERVICE'
      const payload = {...this.scope,nonce:this.nonce,category:categoryCode,suspend,notes,photo,
        clean:checks.includes('clean'),energy:checks.includes('energy'),safe:checks.includes('safe')}
      await api.post('fleet/register',payload)
      wx.navigateBack()
    })
  },
  restore() {
    form.run(this,async()=>{
      if(!await form.confirm('恢复车辆','确认维修已完成，车辆可以重新投入运营或整备？')) return
      await api.post('fleet/restore',this.scope)
      wx.navigateBack()
    })
  },
  scan(e) {
    const issue = e.currentTarget.dataset.issue
    wx.scanCode({onlyFromCamera:true,success:({result})=>form.run(this,async()=>{
      await api.post('fleet/key',{...this.scope,code:result,issue,deposit:issue?form.cent(this.data.deposit):0})
      api.info('登记成功',issue?'已领用钥匙':'已归还钥匙')
    })})
  }
})
