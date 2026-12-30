const api = require('../../lib/api')
const form = require('../../lib/forms')
const {money} = require('../../lib/trip')

Page({
  data: {busy:false,error:'',states:['待发起','待生成','待签署','已签署','签署失败','已撤销']},
  edit:form.edit,
  photo:form.photo,

  onLoad(options) {
    this.scope=form.query(options)
    this.setData({staff:!!options.store})
    this.refresh()
  },
  onShow() {
    if(this.launched) { this.launched=false; this.refresh() }
  },
  launch() {
    form.run(this,async()=>{
      const {order,contract,creditRequest}=this.data
      const request=order.status===1?creditRequest:contract.contractNo
      const {appId,path}=await api.get('channel/launch',{request})
      if(!/^wx[0-9a-zA-Z]{16}$/.test(appId) || !path.startsWith('pages/')) throw new Error('请联系门店确认办理入口')
      await new Promise((resolve,reject)=>wx.navigateToMiniProgram({appId,path,envVersion:'release',
        success:()=>{this.launched=true;resolve()}, fail:()=>reject(new Error('未打开渠道小程序，请重试'))}))
    })
  },
  archive() { api.preview(this.scope,'CONTRACT') },
  refresh() { form.run(this,()=>this.load()) },
  async load() {
    const {order} = await api.get(this.scope.storeId?'work/order':'order',this.scope)
    if(!this.scope.storeId && order.status===1) {
      const overview=await api.get('provider/overview')
      const state=overview.requests.find(r=>r.type==='CREDIT' && r.entity===order.id)
      this.setData({creditRequest:state && state.status===2?state.request:'',credit:state?(state.summary || ['','待受理','评估中','待确认','评估通过，待冻结授权','未通过，按普通押金支付'][state.status]):''})
    }
    const contract = await api.get('provider/contract',this.scope)
    let terms=contract.terms
    try { const copy=JSON.parse(terms); terms=copy.text || copy.content || terms } catch(e) {}
    this.setData({order,contract,terms,deposit:money(order.deposit)})
  },
  request(e) {
    form.run(this,async()=>{
      const credit=e.currentTarget.dataset.action==='credit'
      const note=credit?'同意为本订单申请信用评估。获得免押授权前仍按普通押金支付。':'已阅读当前合同条款，确认申请电子签署？提交后仍需完成渠道签署。'
      if(!await form.confirm(credit?'授权信用评估':'申请签署',note)) return
      const {templateId,revision,digest} = this.data.contract
      await api.post(credit?'provider/credit':'provider/sign',{...this.scope,consent:true,
        ...(credit?{}:{templateId,revision,digest})})
      api.info('申请已记录','请等待服务受理，最终结果以渠道确认状态为准。')
      await this.load()
    })
  }
})
