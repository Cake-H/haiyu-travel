const config = require('../config')
const key = 'haiyu:' + config.tenant + ':' + config.baseUrl
const token = () => wx.getStorageSync(key)
let restoringPromise = null

function clear() {
  wx.removeStorageSync(key)
  wx.removeStorageSync(key + ':expires')
  const state = getApp().globalData
  state.assistedPhone = null
  state.trip = null
  state.car = null
  state.session++
}

function isTokenExpired() {
  const auth = token()
  if (!auth) return false
  const deadline = Number(wx.getStorageSync(key + ':expires'))
  return deadline > 0 && Date.now() >= deadline
}

function send(path, data = {}, method = 'GET') {
  const session = getApp().globalData.session
  const auth = token()
  if (restoringPromise && path !== '/haiyu/mini/session/restore' && path !== '/member/auth/logout') {
    return restoringPromise.then(() => {
      throw new Error(token() ? '登录状态已更新，请核对账号后重试' : '登录已过期，请重新登录')
    })
  }
  if (auth && path !== '/member/auth/logout' && isTokenExpired()) {
    return restore().then(() => {
      throw new Error(token() ? '登录状态已更新，请核对账号后重试' : '登录已过期，请重新登录')
    })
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
  wx.setStorageSync(key + ':bound', method === 'weixin-mini-app-login')
  if (!result.accessToken) throw new Error('登录失败')
  wx.setStorageSync(key, result.accessToken)
  if (Number(result.expiresTime) > Date.now()) wx.setStorageSync(key + ':expires', Number(result.expiresTime))
  getApp().globalData.session++
}

function restore() {
  if (restoringPromise) return restoringPromise
  restoringPromise = (async () => {
    if (isTokenExpired()) clear()
    if (token() || !wx.getStorageSync(key + ':bound')) return
    const info = typeof wx.getAccountInfoSync === 'function' ? wx.getAccountInfoSync() : null
    const appId = info && info.miniProgram && info.miniProgram.appId || ''
    if (!appId.startsWith('wx')) return
    const session = getApp().globalData.session
    try {
      const code = await new Promise((resolve, reject) => wx.login({ success: r => resolve(r.code), fail: reject }))
      if (!code || getApp().globalData.session !== session) return
      const result = await post('session/restore', { code })
      if (!result || !result.accessToken || getApp().globalData.session !== session) return
      wx.setStorageSync(key, result.accessToken)
      if (Number(result.expiresTime) > Date.now()) wx.setStorageSync(key + ':expires', Number(result.expiresTime))
      getApp().globalData.session++
    } catch (e) { /* 未绑定、未配置或网络不可用时继续游客浏览 */ }
  })().finally(() => {
    restoringPromise = null
  })
  return restoringPromise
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

function parsePayParams(raw) {
  if (raw == null || (typeof raw === 'string' && !raw.trim())) {
    throw new Error('支付参数为空，请刷新页面核对支付状态')
  }
  let parsed = raw
  if (typeof raw === 'string') {
    try {
      parsed = JSON.parse(raw)
    } catch (_) {
      throw new Error('支付参数格式异常，请刷新核对状态')
    }
  }
  if (!parsed || typeof parsed !== 'object' || !parsed.timeStamp || !parsed.nonceStr || !parsed.paySign) {
    throw new Error('支付调起参数不完整，请刷新后重试')
  }
  return parsed
}

async function pollUntil(fetcher, predicate, attempts = 5, intervalMs = 1200) {
  let latest = null
  for (let i = 0; i < attempts; i++) {
    latest = await fetcher()
    if (predicate(latest)) return latest
    if (i < attempts - 1) {
      await new Promise(resolve => setTimeout(resolve, intervalMs))
    }
  }
  return latest
}

function upload(filePath, formData, path = 'work/photo') {
  if (isTokenExpired()) {
    return restore().then(() => {
      throw new Error(token() ? '登录状态已更新，请重新上传' : '登录已过期，请重新登录')
    })
  }
  const session = getApp().globalData.session
  const auth = token()
  return new Promise((resolve, reject) => {
    wx.uploadFile({
      url: config.baseUrl + '/haiyu/mini/' + path, name: 'file', filePath, formData,
      header: { 'tenant-id': config.tenant, terminal: '10', ...(auth ? { Authorization: 'Bearer ' + auth } : {}) },
      success(res) {
        if (session !== getApp().globalData.session) return reject(new Error('登录状态已变化'))
        if (res.statusCode === 401) {
          clear()
          return reject(new Error('登录已过期，请重新登录'))
        }
        try {
          const result = JSON.parse(res.data)
          if (result.code === 0) return resolve(result.data)
          if (result.code === 401) {
            clear()
            return reject(new Error('登录已过期，请重新登录'))
          }
          reject(new Error(result.msg || '上传失败'))
        } catch (e) { reject(new Error('未收到上传确认，请重试')) }
      },
      fail: () => reject(new Error('上传中断，请检查网络后重试'))
    })
  })
}

async function preview(scope, type, receipt = '', side = 0) {
  if (isTokenExpired()) {
    await restore()
    return warn(token() ? '登录状态已更新，请重试查看凭证' : '登录已过期，请重新登录')
  }
  const session = getApp().globalData.session
  let grant
  try {
    grant = await post('file/grant', {
      number: scope.number,
      storeId: scope.storeId || undefined,
      type,
      receipt: receipt || undefined,
      side: Number(side) || 0
    })
  } catch (e) {
    return warn(e)
  }
  if (session !== getApp().globalData.session) return
  if (!grant || typeof grant.path !== 'string' || !grant.path.startsWith('/haiyu/mini/file/redeem?token=')) {
    return warn('凭证授权无效，请刷新状态')
  }
  const auth = token()
  wx.downloadFile({
    url: config.baseUrl + grant.path,
    header: { 'tenant-id': config.tenant, terminal: '10', ...(auth ? { Authorization: 'Bearer ' + auth } : {}) },
    success: r => {
      if (session !== getApp().globalData.session) return
      if (r.statusCode === 401) {
        clear()
        return warn('登录已过期，请重新登录')
      }
      const mime = (r.header || {})['Content-Type'] || (r.header || {})['content-type'] || ''
      if (r.statusCode !== 200 || mime.includes('json')) return warn('凭证暂不可用，请刷新状态')
      if (type === 'HANDOVER') wx.previewImage({ urls: [r.tempFilePath], fail: () => warn('照片暂不可用') })
      else wx.openDocument({ filePath: r.tempFilePath, fileType: 'pdf', showMenu: false, fail: () => warn('文件暂不可用') })
    },
    fail: () => warn('下载失败，请检查网络或合法域名')
  })
}

async function deliveryPoint(p) {
  const point = { latitude: p.latitude, longitude: p.longitude }
  let address = p.address
  if (token()) {
    try { address = await post('channel/address', point) || address } catch (_) { /* 保留地图原始地址 */ }
  }
  return { ...point, address: [address, p.name].filter(Boolean).join(' ') }
}

module.exports = {
  deliveryPoint, preview, restore, send, get, post, login, logout,
  token, ensure, go, warn, info, upload, parsePayParams, pollUntil
}
