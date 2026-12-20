import { api } from './http'

export const authApi = {
  login: (payload) => api('/auth/login', { method: 'POST', body: payload, auth: false }),
  logout: () => api('/auth/logout', { method: 'POST', timeout: 10000 }),
  me: () => api('/auth/me', { timeout: 10000 }),
}

export const metaApi = {
  get: () => api('/meta'),
}

export const ticketApi = {
  list: (params = {}) => {
    const search = new URLSearchParams()
    Object.entries(params).forEach(([k, v]) => {
      if (v !== undefined && v !== null && v !== '') search.set(k, v)
    })
    const qs = search.toString()
    return api(`/tickets${qs ? `?${qs}` : ''}`)
  },
  detail: (id) => api(`/tickets/${id}`),
  create: (payload) => api('/tickets', { method: 'POST', body: payload, timeout: 30000 }),
  assign: (id, payload) => api(`/tickets/${id}/assign`, { method: 'POST', body: payload, timeout: 30000 }),
  suggestions: (id) => api(`/tickets/${id}/suggestions`, { timeout: 20000 }),
  mergeCandidates: (id) => api(`/tickets/${id}/merge-candidates`, { timeout: 15000 }),
  merge: (id, targetTicketId) => api(`/tickets/${id}/merge`, { method: 'POST', body: { targetTicketId }, timeout: 30000 }),
  similarCases: (id) => api(`/tickets/${id}/similar-cases`, { timeout: 15000 }),
  actionBrief: (id) => api(`/tickets/${id}/action-brief`, { timeout: 20000 }),
  resonate: (id, payload) => api(`/tickets/${id}/resonate`, { method: 'POST', body: payload, timeout: 30000 }),
  progress: (id, payload) => api(`/tickets/${id}/progress`, { method: 'POST', body: payload, timeout: 30000 }),
  resolve: (id, payload) => api(`/tickets/${id}/resolve`, { method: 'POST', body: payload, timeout: 30000 }),
  accept: (id, payload) => api(`/tickets/${id}/accept`, { method: 'POST', body: payload, timeout: 30000 }),
  reopen: (id, payload) => api(`/tickets/${id}/reopen`, { method: 'POST', body: payload, timeout: 30000 }),
  comment: (id, payload) => api(`/tickets/${id}/comments`, { method: 'POST', body: payload, timeout: 30000 }),
}

export const aiApi = {
  analyzeVoice: (file, onProgress) => {
    const form = new FormData()
    form.append('file', file, file.name || '现场录音.webm')
    return api('/ai/analyze-voice', { method: 'POST', body: form, timeout: 180000 })
  },
  analyzeText: (text) => api('/ai/analyze-text', { method: 'POST', body: { text }, timeout: 30000 }),
  interview: (payload) => api('/ai/interview', { method: 'POST', body: payload, timeout: 30000 }),
}

export const statsApi = {
  overview: () => api('/stats/overview', { timeout: 20000 }),
  insights: () => api('/stats/insights', { timeout: 20000 }),
  handover: () => api('/stats/handover', { timeout: 20000 }),
  atlas: () => api('/stats/atlas', { timeout: 20000 }),
}

export const echoBoardApi = {
  list: () => api('/echo-board', { timeout: 20000 }),
}

export const recheckApi = {
  mine: () => api('/rechecks/mine', { timeout: 20000 }),
  respond: (ticketId, payload) => api(`/tickets/${ticketId}/recheck`, { method: 'POST', body: payload, timeout: 30000 }),
  guardian: () => api('/guardian/overview', { timeout: 20000 }),
}
