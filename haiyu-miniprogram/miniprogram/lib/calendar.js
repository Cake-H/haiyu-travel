const { period } = require('./trip')
const pad = number => String(number).padStart(2, '0')
const week = ['一','二','三','四','五','六','日']

function dateKey(date) {
  return [date.getFullYear(), pad(date.getMonth() + 1), pad(date.getDate())].join('-')
}
// 用门店墙上时钟与不带偏移量的租期比较。车队调拨及违章登记仍由本机时间转 UTC。
function wallTime(now, zone) {
  if (zone === 'Asia/Shanghai') return new Date(now.getTime()+8*3600000).toISOString().slice(0,19)
  if (zone && typeof Intl !== 'undefined') {
    try {
      const fmt = new Intl.DateTimeFormat('en-GB', {timeZone:zone, hourCycle:'h23',
        year:'numeric',month:'2-digit',day:'2-digit',hour:'2-digit',minute:'2-digit'})
      const parts = {}
      fmt.formatToParts(now).forEach(p=>{parts[p.type]=p.value})
      return parts.year+'-'+parts.month+'-'+parts.day+'T'+parts.hour+':'+parts.minute+':00'
    } catch (_) { /* 旧基础库缺少时区数据时使用本机时间，服务端仍会校验 */ }
  }
  return dateKey(now)+'T'+pad(now.getHours())+':'+pad(now.getMinutes())+':00'
}
function shift(date, days, months = 0) {
  const [year, month, day] = date.split('-').map(Number)
  return dateKey(new Date(year, month - 1 + months, day + days))
}
function weekday(key) {
  const [year, month, day] = key.split('-').map(Number)
  return (new Date(year, month - 1, day).getDay() + 6) % 7
}
function shortDate(key) {
  return key ? Number(key.slice(5,7)) + '月' + Number(key.slice(8)) + '日' : '请选择'
}
function summary(data) {
  return ['start','end'].map(part => {
    const key = data[part + 'Date']
    return { part, date:shortDate(key), week:key ? '周' + week[weekday(key)] : '', time:data[part + 'Time'] }
  })
}
function monthGrid(month, draft, minimum, today) {
  const first = month + '-01'
  const count = Number(shift(first, -1, 1).slice(8))
  const offset = weekday(first)
  return Array.from({length:offset+count}, (_, i) => {
    const day = i + 1 - offset
    if (day < 1) return {key:'blank'+i}
    const key = month + '-' + pad(day)
    const {startDate, endDate} = draft
    return { key, day, disabled:key < minimum, today:key === today,
      inside:key > startDate && key < endDate,
      first:key === startDate, last:key === endDate }
  })
}
function selectDay(draft, active, key, locked) {
  if (locked || (active === 'end' && key >= draft.startDate)) {
    return { draft:{...draft,endDate:key}, active:locked?'end':'start' }
  }
  return { draft:{...draft,startDate:key,endDate:''}, active:'end' }
}
function validate(d, rental, locked, now = new Date(), zone) {
  if (!d.endDate) return {message:'请选择结束日期'}
  const when = period(d.startDate,d.startTime,d.endDate,d.endTime)
  if (!(when.days > 0)) return {message:'结束时间须晚于开始时间'}
  if (rental && when.days > 366) return {message:'租期最长为 366 天'}
  if (rental && !locked && when.start <= wallTime(now,zone)) {
    return {message:'请选择未来的取车时间'}
  }
  return {when}
}
module.exports = {week,summary,monthGrid,selectDay,validate,shift,pad,wallTime}
