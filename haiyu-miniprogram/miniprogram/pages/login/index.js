const api = require('../../lib/api')
const config = require('../../config')
Page({
  data: { busy:false, wechat: (wx.getAccountInfoSync().miniProgram.appId || '').startsWith('wx'),
    local: config.baseUrl.startsWith('http://127.0.0.1:') },
  async authenticate(method,data) {
    if (this.data.busy) return
    this.setData({busy:true,error:''})
    try {
      await api.login(method,data)
      wx.navigateBack()
    } catch (e) { this.setData({error:e.message}) }
    finally { this.setData({busy:false}) }
  },
  password(e) {
    const {mobile,password} = e.detail.value
    if (!/^1\d{10}$/.test(mobile) || !password) return api.warn('请填写手机号和密码')
    this.authenticate('login',{mobile,password})
  },
  phone(e) {
    const phoneCode = e.detail.code
    if (!phoneCode) return api.warn('未获得手机号授权')
    wx.login({
      success: ({code}) => this.authenticate('weixin-mini-app-login',{phoneCode,loginCode:code,state:code}),
      fail: () => api.warn('微信授权失败，请重试')
    })
  }
})
