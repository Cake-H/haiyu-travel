const api = require('../../lib/api')
const form = require('../../lib/forms')


Page({
  data: {busy:false,error:'',labels:['身份证人像面','身份证国徽面','驾驶证主页','驾驶证副页'],files:[0,0,0,0],store:0,
    states:['','等待受理','核验中','待本人确认','已完成','未通过'],stores:[],wechat:false},
  edit:form.edit,
  photo:form.photo,

  onShow() { form.run(this,()=>this.load()) },
  async load() {
    const [stores,me,info] = await Promise.all([api.get('stores'),api.get('me'),api.get('provider/overview')])
    this.setData({stores,me,expiry:info.expiry,requests:info.requests.filter(i=>i.type==='OCR'),
      wechat:wx.getAccountInfoSync().miniProgram.appId.startsWith('wx')})
  },
  submit() {
    form.run(this,async()=>{
      const {files,stores,store} = this.data
      if(!stores[store] || files.some(f=>!f)) throw new Error('请选择门店，上传全部证件照片')
      if(!await form.confirm('授权核验','同意平台将以上证件用于本人实名、准驾车型及有效期核验？服务未开通时申请将等待受理。')) return
      await api.post('provider/identity',{files,storeId:stores[store].id,consent:true})
      this.setData({files:[0,0,0,0]})
      await this.load()
    })
  },
  confirm(e) {
    form.run(this,async()=>{
      await api.post('provider/confirm',e.currentTarget.dataset)
      await this.load()
    })
  },
  rebind(e) {
    if(!e.detail.code) return
    form.run(this,async()=>{
      await api.post('provider/rebind',{code:e.detail.code})
      await this.load()
    })
  }
})
