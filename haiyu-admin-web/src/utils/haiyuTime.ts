/**
 * 将后端返回的 UTC 时间字符串转换为指定时区（默认浏览器本地/北京时间）可读格式。
 */
export function formatUtcToLocal(utc?: string | null, timeZone?: string): string {
  if (!utc) return '—'
  const trimmed = String(utc).trim()
  if (!trimmed) return '—'
  let iso = trimmed.includes('T') ? trimmed : trimmed.replace(' ', 'T')
  if (/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/.test(iso)) {
    iso += ':00'
  }
  if (!/[zZ]|[+-]\d{2}:?\d{2}$/.test(iso)) {
    iso += 'Z'
  }
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) return trimmed
  try {
    return new Intl.DateTimeFormat('sv-SE', {
      timeZone: timeZone || Intl.DateTimeFormat().resolvedOptions().timeZone || 'Asia/Shanghai',
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      second: trimmed.length >= 19 ? '2-digit' : undefined,
      hourCycle: 'h23'
    }).format(date)
  } catch {
    return trimmed
  }
}

/** 分转元字符串（保留两位小数） */
export function centToYuan(cent?: number | string | null): string {
  const num = Number(cent ?? 0)
  if (!Number.isFinite(num)) return '0.00'
  return (num / 100).toFixed(2)
}
