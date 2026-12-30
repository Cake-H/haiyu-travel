const config = require('../config')
const key = 'haiyu:' + config.tenant + ':' + config.baseUrl
const token = () => wx.getStorageSync(key)

function clear() {
  wx.removeStorageSync(key)
  wx.removeStorageSync(key + ':expires')
  const state = getApp().globalData
  state.assistedPhone = null
  state.trip = null
  state.car = null
  state.session++
}

function send(path, data = {}, method = 'GET') {
  const session = getApp().globalData.session
  const auth = token()
  if (auth && path !== '/member/auth/logout') {
    const deadline = Number(wx.getStorageSync(key + ':expires'))
    if (deadline > 0 && Date.now() >= deadline) {
      clear()
      return restore().then(()=>{
        throw new Error(token()?'登录状态已更新，请核对账号后重试':'登录已过期，请重新登录')
      })
    }
  }
  return new Promise((resolve, reject) => {
    wx.request({
      url: config.baseUrl + path, data, method, timeout: 15000,
      header: {
        'tenant-id': config.tenant, terminal: '10',
        ...(auth ? { Authorization: 'Bearer ' + auth } : {})
      },
      success({ statusCode, data: result }) {
        if (session !== getApp().globalData.session) return reject(new Error('登录状态已变化'))
        if (statusCode === 401 || result && result.code === 401) {
          clear()
          return reject(new Error('登录已过期，请重新登录'))
        }
        if (statusCode !== 200 || !result || result.code !== 0) {
          return reject(new Error(result && result.msg || '服务暂不可用，请稍后重试'))
        }
        resolve(result.data)
      },
      fail() { reject(new Error('连接失败，请检查网络后重试')) }
    })
  })
}

const get = (path, data) => send('/haiyu/mini/' + path, data)
const post = (path, data) => send('/haiyu/mini/' + path, data, 'POST')
async function login(method, data) {
  const result = await send('/member/auth/' + method, data, 'POST')
  wx.setStorageSync(key + ':bound',method==='weixin-mini-app-login')
  if (!result.accessToken) throw new Error('登录失败')
  wx.setStorageSync(key, result.accessToken)
  if(Number(result.expiresTime)>Date.now()) wx.setStorageSync(key + ':expires',Number(result.expiresTime))
  getApp().globalData.session++
}
async function restore() {
  const deadline = Number(wx.getStorageSync(key + ':expires'))
  if (token() && deadline>0 && Date.now()>=deadline) clear()
  if (token() || !wx.getStorageSync(key + ':bound') || !wx.getAccountInfoSync().miniProgram.appId.startsWith('wx')) return
  const session = getApp().globalData.session
  try {
    const code = await new Promise((resolve,reject)=>wx.login({success:r=>resolve(r.code),fail:reject}))
    if (!code || getApp().globalData.session!==session) return
    const result = await post('session/restore',{code})
    if (!result || !result.accessToken || getApp().globalData.session!==session) return
    wx.setStorageSync(key,result.accessToken)
    if(Number(result.expiresTime)>Date.now()) wx.setStorageSync(key + ':expires',Number(result.expiresTime))
    getApp().globalData.session++
  } catch(e) { /* 未绑定、未配置或网络不可用时继续游客浏览 */ }
}
async function logout() {
  wx.removeStorageSync(key + ':bound')
  try {
    await send('/member/auth/logout', {}, 'POST')
  } finally {
    clear()
  }
}

function go(page, query = '') {
  wx.navigateTo({ url: '/pages/' + page + '/index' + query })
}
function ensure() {
  if (token()) return true
  go('login')
  return false
}
const warn = error => wx.showToast({ title: error.message || error, icon: 'none', duration: 2500 })
const info = (title, content) => wx.showModal({ title, content, showCancel: false, confirmColor: '#88601e' })
function upload(filePath, formData, path='work/photo') {
  const session = getApp().globalData.session
  return new Promise((resolve,reject) => {
    wx.uploadFile({
      url: config.baseUrl+'/haiyu/mini/'+path, name:'file', filePath, formData,
      header:{ 'tenant-id':config.tenant, terminal:'10', Authorization:'Bearer '+token() },
      success(res) {
        if (session !== getApp().globalData.session) return reject(new Error("登录状态已变化"))
        try {
          const result = JSON.parse(res.data)
          if(result.code===0) return resolve(result.data)
          if(result.code===401) clear()
          reject(new Error(result.msg || '上传失败'))
        } catch(e) { reject(new Error('未收到上传确认，请重试')) }
      },
      fail:()=>reject(new Error('上传中断，请检查网络后重试'))
    })
  })
}
function preview(scope, type, receipt='', side=0) {
  const session = getApp().globalData.session
  const params = {...scope,type,receipt,side}
  const query = Object.keys(params).map(k=>k+'='+encodeURIComponent(params[k])).join('&')
  wx.downloadFile({
    url:config.baseUrl+'/haiyu/mini/file?'+query,
    header:{'tenant-id':config.tenant,terminal:'10',Authorization:'Bearer '+token()},
    success:r=>{
      if (session!==getApp().globalData.session) return
      const mime = (r.header||{})['Content-Type'] || (r.header||{})['content-type'] || ''
      if (r.statusCode!==200 || mime.includes('json')) return warn('凭证暂不可用，请刷新状态')
      if (type==='HANDOVER') wx.previewImage({urls:[r.tempFilePath],fail:()=>warn('照片暂不可用')})
      else wx.openDocument({filePath:r.tempFilePath,fileType:'pdf',showMenu:false,fail:()=>warn('文件暂不可用')})
    },fail:()=>warn('下载失败，请检查网络或合法域名')
  })
}
async function deliveryPoint(p) {
  const point = {latitude:p.latitude, longitude:p.longitude}
  let address = p.address
  if (token()) {
    try { address = await post('channel/address',point) || address } catch (_) { /* 保留地图原始地址 */ }
  }
  return {...point,address:[address,p.name].filter(Boolean).join(' ')}
}

module.exports = { deliveryPoint, preview, restore, send, get, post, login, logout, token, ensure, go, warn, info, upload }
