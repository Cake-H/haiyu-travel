const api = require('../../lib/api')
Page({
  data: { me:null, coupons:[], error:'', busy:false },
  onShow() {
    const bar = this.getTabBar()
    if (bar) bar.setData({active:1})
    this.refresh()
  },
  async refresh() {
    const id = this.requestId = (this.requestId || 0) + 1
    this.setData({ me:null, level:null, coupons:[], error:'', busy:!!api.token() })
    if (getApp().sessionReady) await getApp().sessionReady
    if (!api.token()) { this.setData({busy:false});return }
    try {
      const me = await api.get('me')
      if (id !== this.requestId) return
      this.setData({me})
      const coupons = await api.get('coupons')
      if (id === this.requestId) this.setData({coupons})
      const member = await api.send('/member/user/get')
      if (member && id === this.requestId) this.setData({level:member.level || null,point:member.point || 0})
    } catch(e) { if (id === this.requestId) this.setData({error:e.message}) }
    finally { if (id === this.requestId) this.setData({busy:false}) }
  },
  login() { api.go('login') },
  orders() { if(api.ensure()) api.go('orders') },
  work() { if (this.data.me && this.data.me.branches.length) api.go('work') },
  verify() { if(api.ensure()) api.go('credentials') },
  notices() { if(api.ensure()) api.go('notices') },
  tickets() { if(api.ensure()) api.go('tickets') },
  benefits() { if(api.ensure()) api.go('benefits') },
  logout() {
    wx.showModal({title:'退出登录',content:'退出后将清除本机的租车选择。',success:async ({confirm})=>{
      if (!confirm) return
      try { await api.logout() } catch(e) { api.warn('本机已退出，服务端会话注销失败') }
      this.refresh()
    }})
  }
})
