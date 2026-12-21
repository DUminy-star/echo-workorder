// v1.6 前端即时 SLA 显示；值守台统计由后端 EchoGuardianService 用相同公开阈值计算。
export const SLA_POLICY = {
  CRITICAL: { dispatch: 15, resolve: 120, label: '紧急' },
  HIGH: { dispatch: 30, resolve: 480, label: '高' },
  NORMAL: { dispatch: 240, resolve: 1440, label: '普通' },
  LOW: { dispatch: 1440, resolve: 4320, label: '低' },
}

export function formatSlaSpan(minutes) {
  const m = Math.max(0, Math.round(minutes))
  if (m < 1) return '不到 1 分钟'
  if (m < 60) return `${m} 分钟`
  if (m < 1440) return `${Math.floor(m / 60)} 小时${m % 60 ? ` ${m % 60} 分` : ''}`
  return `${Math.floor(m / 1440)} 天${Math.floor((m % 1440) / 60) ? ` ${Math.floor((m % 1440) / 60)} 小时` : ''}`
}

export function slaInfo(ticket, now = Date.now()) {
  if (!ticket || !SLA_POLICY[ticket.urgency]) return null
  if (!['PENDING_DISPATCH', 'PROCESSING', 'PENDING_ACCEPTANCE'].includes(ticket.status)) return null
  if (ticket.status === 'PENDING_ACCEPTANCE') {
    return { state: 'PAUSED', phase: '待验收 · 计时暂停', label: '待验收 · SLA 暂停', remainingMinutes: 0 }
  }
  if (!ticket.createdAt) return null
  const dispatchPhase = ticket.status === 'PENDING_DISPATCH'
  const windowMinutes = SLA_POLICY[ticket.urgency][dispatchPhase ? 'dispatch' : 'resolve']
  const start = new Date(ticket.createdAt).getTime()
  if (!Number.isFinite(start)) return null
  const due = start + windowMinutes * 60000
  const remaining = Math.ceil((due - now) / 60000)
  const soonLimit = Math.min(60, Math.max(10, Math.round(windowMinutes * 0.2)))
  const state = remaining < 0 ? 'OVERDUE' : remaining <= soonLimit ? 'DUE_SOON' : 'ON_TRACK'
  const phase = dispatchPhase ? '等待接单' : '处理中'
  const label = state === 'OVERDUE' ? `SLA 已超时 ${formatSlaSpan(-remaining)}` : `SLA 剩余 ${formatSlaSpan(remaining)}`
  return { state, phase, label, remainingMinutes: remaining, dueAt: due, windowMinutes }
}
