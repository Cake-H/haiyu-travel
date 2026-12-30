// 支持 SaaS 第三方平台 ext.json 动态下发 baseUrl 与 tenant；本地开发默认指向本机联调网关。
// 正式发布（release）必须在 ext.json 或构建配置中注入备案 HTTPS 网关与真实企业编号。
const defaults = {
  baseUrl: 'http://127.0.0.1:48080/app-api',
  tenant: '174'
}

function resolveExt() {
  if (typeof wx === 'undefined' || typeof wx.getExtConfigSync !== 'function') {
    return {}
  }
  try {
    return wx.getExtConfigSync() || {}
  } catch (_) {
    return {}
  }
}

function resolveEnvVersion() {
  if (typeof wx === 'undefined' || typeof wx.getAccountInfoSync !== 'function') {
    return 'develop'
  }
  try {
    return (wx.getAccountInfoSync().miniProgram || {}).envVersion || 'develop'
  } catch (_) {
    return 'develop'
  }
}

const ext = resolveExt()
const envVersion = resolveEnvVersion()
const baseUrl = String(ext.baseUrl || defaults.baseUrl).replace(/\/+$/, '')
const tenant = String(ext.tenant || defaults.tenant)

if (envVersion === 'release' && !/^https:\/\//i.test(baseUrl)) {
  throw new Error('生产版本小程序必须通过 ext.json 配置 HTTPS 网关地址与真实租户编号')
}

module.exports = { baseUrl, tenant, envVersion }
