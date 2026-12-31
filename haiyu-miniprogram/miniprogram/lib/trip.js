const pad = n => String(n).padStart(2, '0')
function dateAfter(days) {
  const now = new Date()
  now.setDate(now.getDate() + days)
  return [now.getFullYear(), pad(now.getMonth() + 1), pad(now.getDate())].join('-')
}
function label(date) {
  return date.slice(5, 7) + '月' + date.slice(8) + '日'
}
function period(startDate, startTime, endDate, endTime) {
  const start = startDate + 'T' + startTime + ':00'
  const end = endDate + 'T' + endTime + ':00'
  // 仅用于日期控件提示。可租性、计费天数、费用均取服务端响应。
  const days = Math.ceil((Date.parse(end + 'Z') - Date.parse(start + 'Z')) / 86400000)
  return { start, end, days, from: label(startDate) + ' ' + startTime, to: label(endDate) + ' ' + endTime }
}
function money(cent) {
  const value = String(Math.abs(cent)).padStart(3, '0')
  return (cent < 0 ? '-' : '') + '¥' + value.slice(0, -2) +
    (value.endsWith('00') ? '' : '.' + value.slice(-2))
}
const states = ['全部', '待支付', '待签约', '待取车', '租赁中', '待还车验收', '待结算', '已完成', '已取消']
function carView(car) {
  let photos = []
  if (car.gallery) {
    try { photos = JSON.parse(car.gallery) } catch (error) { photos = car.gallery.split(',') }
  }
  const pictures = [car.picture].concat(Array.isArray(photos) ? photos : []).filter(Boolean)
  return { ...car, pictures: [...new Set(pictures)], dailyText: money(car.daily), depositText: money(car.deposit),
    spec: [car.seats + '座', car.gearbox === 2 ? '自动挡' : '手动挡',
      ['', '燃油', '纯电', '混合动力'][car.energy], car.license].join('  ·  ') }
}
function orderView(order) {
  return { ...order, state: states[order.status], total: money(order.payable), security: money(order.deposit) }
}
function formatLocalTime(utc) {
  if (!utc) return '—'
  const text = String(utc).trim()
  if (!text) return '—'
  let iso = text.includes('T') ? text : text.replace(' ', 'T')
  if (/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/.test(iso)) iso += ':00'
  if (!/[zZ]|[+-]\d{2}:?\d{2}$/.test(iso)) iso += 'Z'
  const d = new Date(iso)
  if (Number.isNaN(d.getTime())) return text
  return [d.getFullYear(), pad(d.getMonth() + 1), pad(d.getDate())].join('-') + ' ' +
    pad(d.getHours()) + ':' + pad(d.getMinutes())
}
module.exports = { dateAfter, period, money, states, carView, orderView, formatLocalTime }
