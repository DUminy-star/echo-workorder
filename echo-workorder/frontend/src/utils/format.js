export const ROLE_LABEL = {
  REPORTER: '报修人',
  DISPATCHER: '调度员',
  TECHNICIAN: '维修人员',
}

export const STATUS_META = {
  PENDING_DISPATCH: { label: '待派单', tone: 'pending', hint: '等待调度员安排维修人员' },
  PROCESSING: { label: '处理中', tone: 'processing', hint: '维修人员正在处理' },
  PENDING_ACCEPTANCE: { label: '待验收', tone: 'acceptance', hint: '维修已完成，等待报修人确认' },
  CLOSED: { label: '已闭环', tone: 'closed', hint: '已通过验收，工单闭环' },
  MERGED: { label: '已并单', tone: 'merged', hint: '已并入主工单，后续以主工单为准' },
}

export const STATUS_ORDER = ['PENDING_DISPATCH', 'PROCESSING', 'PENDING_ACCEPTANCE', 'CLOSED', 'MERGED']

export const URGENCY_META = {
  LOW: { label: '低', tone: 'low', rank: 0 },
  NORMAL: { label: '普通', tone: 'normal', rank: 1 },
  HIGH: { label: '高', tone: 'high', rank: 2 },
  CRITICAL: { label: '紧急', tone: 'critical', rank: 3 },
}

export const URGENCY_ORDER = ['LOW', 'NORMAL', 'HIGH', 'CRITICAL']

export const EVENT_META = {
  CREATED: { label: '提交报修', tone: 'ink' },
  ASSIGNED: { label: '派单', tone: 'amber' },
  PROGRESS: { label: '处理进展', tone: 'teal' },
  COMMENT: { label: '补充备注', tone: 'gray' },
  RESOLVED: { label: '完成维修', tone: 'green' },
  ACCEPTED: { label: '验收通过', tone: 'green' },
  REOPENED: { label: '申请返工', tone: 'red' },
  MERGED: { label: '并单留痕', tone: 'taupe' },
  ECHO_MERGED: { label: '回声聚合', tone: 'amber' },
  RESONATED: { label: '共鸣回声', tone: 'rose' },
  RECHECK_RECOVERED: { label: '回声复诊·已康复', tone: 'green' },
  RECHECK_RECURRED: { label: '回声复诊·复发返修', tone: 'red' },
}

export const VOICE_KIND_LABEL = {
  REPORT: '报修语音',
  PROGRESS: '维修进展语音',
  DRAFT: '语音草稿',
}

function parseDate(value) {
  if (!value) return null
  const date = value instanceof Date ? value : new Date(value)
  return Number.isNaN(date.getTime()) ? null : date
}

export function pad2(n) {
  return String(n).padStart(2, '0')
}

export function formatFullTime(value) {
  const d = parseDate(value)
  if (!d) return '—'
  return `${d.getFullYear()}年${d.getMonth() + 1}月${d.getDate()}日 ${pad2(d.getHours())}:${pad2(d.getMinutes())}`
}

export function formatDateTime(value) {
  const d = parseDate(value)
  if (!d) return '—'
  return `${d.getMonth() + 1}月${d.getDate()}日 ${pad2(d.getHours())}:${pad2(d.getMinutes())}`
}

export function formatClock(value) {
  const d = parseDate(value)
  if (!d) return '—'
  return `${pad2(d.getHours())}:${pad2(d.getMinutes())}`
}

export function relativeTime(value) {
  const d = parseDate(value)
  if (!d) return ''
  const diff = Date.now() - d.getTime()
  if (diff < 0) return formatDateTime(d)
  const minutes = Math.floor(diff / 60000)
  if (minutes < 1) return '刚刚'
  if (minutes < 60) return `${minutes} 分钟前`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours} 小时前`
  const days = Math.floor(hours / 24)
  if (days < 7) return `${days} 天前`
  return formatDateTime(d)
}

export function formatMinutes(value) {
  if (value === null || value === undefined || Number.isNaN(Number(value))) return '—'
  const m = Number(value)
  if (m < 1) return '不足 1 分钟'
  if (m < 60) return `${Math.round(m)} 分钟`
  const hours = Math.floor(m / 60)
  const mins = Math.round(m % 60)
  if (hours < 24) return mins > 0 ? `${hours} 小时 ${mins} 分` : `${hours} 小时`
  const days = Math.floor(hours / 24)
  return `${days} 天 ${hours % 24} 小时`
}

export function formatTimer(seconds) {
  const m = Math.floor(seconds / 60)
  const s = seconds % 60
  return `${pad2(m)}:${pad2(s)}`
}

export function formatDurationMs(ms) {
  if (!ms && ms !== 0) return '未知时长'
  const total = Math.round(ms / 1000)
  const m = Math.floor(total / 60)
  const s = total % 60
  return m > 0 ? `${m} 分 ${s} 秒` : `${s} 秒`
}

export function formatFileSize(bytes) {
  if (!bytes && bytes !== 0) return ''
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(0)} KB`
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

export function todayHeading(date = new Date()) {
  const weekdays = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
  return `${date.getMonth() + 1}月${date.getDate()}日 ${weekdays[date.getDay()]}`
}

export function greeting(date = new Date()) {
  const h = date.getHours()
  if (h < 11) return '上午好'
  if (h < 13) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
}

export function initials(name) {
  if (!name) return '回'
  return name.trim().slice(0, 1)
}

export function localInputValue(date = new Date()) {
  return `${date.getFullYear()}-${pad2(date.getMonth() + 1)}-${pad2(date.getDate())}T${pad2(date.getHours())}:${pad2(date.getMinutes())}`
}
