const test = require('node:test')
const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const config = require('../miniprogram/config')
const trip = require('../miniprogram/lib/trip')
const api = require('../miniprogram/lib/api')

const key = 'haiyu:' + config.tenant + ':' + config.baseUrl
const storage = new Map()
const state = { session: 0, trip: null, assistedPhone: null, car: null }

global.getApp = () => ({ globalData: state })
global.wx = {
  getAccountInfoSync: () => ({ miniProgram: { appId: 'wx1234567890123456' } }),
  getStorageSync: k => storage.get(k) || '',
  setStorageSync: (k, v) => storage.set(k, v),
  removeStorageSync: k => storage.delete(k),
  showToast: () => {},
  showModal: () => {}
}

test('并发过期请求复用同一个 restore 锁，避免互相覆盖会话', async () => {
  storage.clear()
  state.session = 1
  storage.set(key, 'expired-token')
  storage.set(key + ':expires', Date.now() - 5000)
  storage.set(key + ':bound', true)
  let loginCalls = 0
  let restoreRequests = 0
  wx.login = ({ success }) => {
    loginCalls++
    setTimeout(() => success({ code: 'wx-code-1' }), 15)
  }
  wx.request = ({ url, success }) => {
    if (url.endsWith('/haiyu/mini/session/restore')) {
      restoreRequests++
      setTimeout(() => success({
        statusCode: 200,
        data: { code: 0, data: { accessToken: 'fresh-token', expiresTime: Date.now() + 3600000 } }
      }), 15)
    }
  }
  const [r1, r2] = await Promise.allSettled([api.get('me'), api.get('orders')])
  assert.equal(r1.status, 'rejected')
  assert.equal(r2.status, 'rejected')
  assert.equal(loginCalls, 1)
  assert.equal(restoreRequests, 1)
  assert.equal(storage.get(key), 'fresh-token')
})

test('preview 走 file/grant + file/redeem 一次性票据下载，不直连旧 /file 路径', async () => {
  storage.clear()
  state.session = 2
  storage.set(key, 'valid-token')
  storage.set(key + ':expires', Date.now() + 600000)
  const called = []
  let downloadedUrl = ''
  let openedFile = ''
  wx.request = ({ url, method, data, success }) => {
    called.push({ url, method, data })
    success({
      statusCode: 200,
      data: { code: 0, data: { path: '/haiyu/mini/file/redeem?token=0123456789abcdef0123456789abcdef', expiresInSeconds: 120 } }
    })
  }
  wx.downloadFile = ({ url, success }) => {
    downloadedUrl = url
    success({ statusCode: 200, header: { 'Content-Type': 'application/pdf' }, tempFilePath: '/tmp/contract.pdf' })
  }
  wx.openDocument = ({ filePath }) => { openedFile = filePath }
  await api.preview({ number: 'HY20260001' }, 'CONTRACT')
  assert.equal(called.length, 1)
  assert.ok(called[0].url.endsWith('/haiyu/mini/file/grant'))
  assert.equal(called[0].method, 'POST')
  assert.ok(downloadedUrl.includes('/haiyu/mini/file/redeem?token='))
  assert.equal(openedFile, '/tmp/contract.pdf')
})

test('upload 遇到 HTTP 401 清理令牌并拒绝', async () => {
  storage.clear()
  state.session = 3
  storage.set(key, 'valid-token')
  storage.set(key + ':expires', Date.now() + 600000)
  wx.uploadFile = ({ success }) => success({ statusCode: 401, data: '{"code":401}' })
  await assert.rejects(api.upload('a.jpg', { slot: 0 }), /登录已过期/)
  assert.equal(storage.get(key), undefined)
})

test('parsePayParams 安全拦截空串与非法 JSON，不抛 SyntaxError', () => {
  assert.throws(() => api.parsePayParams(''), /支付参数为空/)
  assert.throws(() => api.parsePayParams('   '), /支付参数为空/)
  assert.throws(() => api.parsePayParams('not-json'), /支付参数格式异常/)
  assert.throws(() => api.parsePayParams('{}'), /支付调起参数不完整/)
  const ok = api.parsePayParams(JSON.stringify({ timeStamp: '1', nonceStr: 'n', paySign: 's', package: 'prepay_id=1' }))
  assert.equal(ok.nonceStr, 'n')
})

test('formatLocalTime 转换 UTC 时间且 pages/change 无重复 edit 键', () => {
  const formatted = trip.formatLocalTime('2026-12-30T08:30:00Z')
  assert.match(formatted, /^\d{4}-\d{2}-\d{2} \d{2}:\d{2}$/)
  const changeSrc = fs.readFileSync(path.resolve(__dirname, '../miniprogram/pages/change/index.js'), 'utf8')
  const editDecls = changeSrc.match(/\bedit\s*[:(]/g) || []
  assert.equal(editDecls.length, 1, 'pages/change/index.js 不得重复声明 edit 属性')
})

test('退出代客页重置 globalData.trip，防止代客行程串入本人下单', () => {
  let page
  global.Page = def => { page = def }
  const file = require.resolve('../miniprogram/pages/customer/index')
  delete require.cache[file]
  require(file)
  state.assistedPhone = '13800000009'
  state.trip = { store: { id: 1 }, customer: { phone: '13800000009' } }
  page.onUnload()
  assert.equal(state.assistedPhone, null)
  assert.equal(state.trip, null)
})
