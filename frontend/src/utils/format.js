const WEEKDAYS = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']

export const STATUS_META = {
  PLANNING: { label: '规划中', tone: 'planning' },
  PACKING: { label: '打包中', tone: 'packing' },
  COMPLETED: { label: '已完成', tone: 'completed' },
}

export const TRANSPORT_OPTIONS = ['飞机', '高铁', '自驾', '其他']

export const ACTIVITY_OPTIONS = ['城市观光', '海边', '游泳', '登山', '商务', '探亲', '其他']

export const SEASON_OPTIONS = ['春', '夏', '秋', '冬']

export const ACTIVITY_TAG_OPTIONS = ['通用', '城市观光', '海边', '游泳', '登山', '商务', '探亲', '其他']

export const SOURCE_LABEL = {
  RULE: '规则生成',
  MANUAL: '手动添加',
  TEMPLATE: '模板复用',
  USER_DEFAULT: '个人必带',
  DEPENDENCY: '套装依赖',
  OMISSION: '遗漏补充',
}

export function parseDate(value) {
  if (!value) return null
  if (value instanceof Date) return value
  const parts = String(value).slice(0, 10).split('-').map(Number)
  if (parts.length !== 3 || parts.some((n) => Number.isNaN(n))) return null
  return new Date(parts[0], parts[1] - 1, parts[2])
}

export function toDateString(date) {
  if (!date) return ''
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

export function startOfToday() {
  const now = new Date()
  return new Date(now.getFullYear(), now.getMonth(), now.getDate())
}

export function addDays(date, days) {
  const next = new Date(date.getFullYear(), date.getMonth(), date.getDate())
  next.setDate(next.getDate() + days)
  return next
}

export function fmtWeight(value, withUnit = true) {
  const num = Number(value || 0)
  if (!Number.isFinite(num)) return withUnit ? '0kg' : '0'
  const text = num.toFixed(2).replace(/\.?0+$/, '')
  return withUnit ? `${text || '0'}kg` : text || '0'
}

export function fmtNumber(value) {
  const num = Number(value || 0)
  return Number.isFinite(num) ? num.toFixed(2).replace(/\.?0+$/, '') || '0' : '0'
}

export function fmtDateCN(value) {
  const date = parseDate(value)
  if (!date) return ''
  return `${date.getMonth() + 1}月${date.getDate()}日`
}

export function fmtDateFull(value) {
  const date = parseDate(value)
  if (!date) return ''
  return `${date.getFullYear()}年${date.getMonth() + 1}月${date.getDate()}日`
}

export function fmtDateWithWeek(value) {
  const date = parseDate(value)
  if (!date) return ''
  return `${date.getMonth() + 1}月${date.getDate()}日 ${WEEKDAYS[date.getDay()]}`
}

export function fmtDateRange(start, end) {
  const a = parseDate(start)
  const b = parseDate(end)
  if (!a || !b) return '日期待确认'
  if (a.getFullYear() === b.getFullYear()) {
    return `${a.getMonth() + 1}月${a.getDate()}日 – ${b.getMonth() + 1}月${b.getDate()}日`
  }
  return `${a.getFullYear()}年${a.getMonth() + 1}月${a.getDate()}日 – ${b.getFullYear()}年${b.getMonth() + 1}月${b.getDate()}日`
}

export function fmtDateTime(value) {
  if (!value) return ''
  const date = new Date(String(value).replace(' ', 'T'))
  if (Number.isNaN(date.getTime())) return String(value).slice(0, 10)
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}

export function todayLabel() {
  const now = new Date()
  return `${now.getMonth() + 1}月${now.getDate()}日 ${WEEKDAYS[now.getDay()]}`
}

export function tripDuration(start, end) {
  const a = parseDate(start)
  const b = parseDate(end)
  if (!a || !b) return 1
  return Math.max(Math.round((b - a) / 86400000) + 1, 1)
}

export function tripCountdown(trip) {
  if (!trip) return { label: '', short: '', tone: 'muted' }
  if (trip.status === 'COMPLETED') {
    return { label: '旅行已结束', short: '已完成', tone: 'muted' }
  }
  const today = startOfToday()
  const start = parseDate(trip.startDate)
  const end = parseDate(trip.endDate)
  if (!start || !end) {
    return { label: '日期待确认', short: '待定日期', tone: 'muted', pendingDate: true }
  }
  const fallbackStart = Math.round((start - today) / 86400000)
  // 优先使用后端返回的 daysUntilStart，保证倒计时口径由服务端统一计算
  const raw = trip.daysUntilStart
  const toStart = raw === null || raw === undefined || raw === '' || !Number.isFinite(Number(raw))
    ? fallbackStart : Number(raw)
  const toEnd = Math.round((end - today) / 86400000)
  if (toStart > 0) {
    return { label: `距出发还有 ${toStart} 天`, short: `${toStart} 天后出发`, toStart, tone: 'normal' }
  }
  if (toEnd >= 0) {
    return { label: `行程进行中 · 第 ${1 - toStart} 天`, short: '行程进行中', activeDay: 1 - toStart, tone: 'active' }
  }
  return { label: '行程日期已过，等待复盘', short: '待复盘', tone: 'muted', overdue: true }
}

export function greeting() {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了'
  if (hour < 11) return '早上好'
  if (hour < 13) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
}

export function statusLabel(status) {
  return STATUS_META[status] ? STATUS_META[status].label : status
}

export function avatarText(name) {
  if (!name) return '行'
  return String(name).trim().slice(0, 1)
}

export function clampPercent(value) {
  const num = Number(value || 0)
  if (!Number.isFinite(num)) return 0
  return Math.max(0, Math.min(100, Math.round(num)))
}

export function splitList(text) {
  return String(text || '')
    .split(/[,，、\s]+/)
    .map((item) => item.trim())
    .filter(Boolean)
}
