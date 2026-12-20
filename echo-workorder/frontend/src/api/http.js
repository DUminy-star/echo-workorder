const API_BASE = import.meta.env.VITE_API_BASE || '/api'
const AUTH_KEY = 'echo_workorder_auth'

export class ApiError extends Error {
  constructor(message, status = 0, payload = null) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.payload = payload
  }
}

function readToken() {
  try {
    const raw = localStorage.getItem(AUTH_KEY)
    if (!raw) return null
    return JSON.parse(raw).token || null
  } catch {
    return null
  }
}

export { AUTH_KEY }

export async function api(path, options = {}) {
  const { method = 'GET', body, signal, timeout = 180000, auth = true } = options
  const headers = { Accept: 'application/json' }
  const token = readToken()
  if (auth && token) headers.Authorization = `Bearer ${token}`
  let payloadBody
  if (body !== undefined) {
    if (body instanceof FormData) {
      payloadBody = body
    } else {
      headers['Content-Type'] = 'application/json'
      payloadBody = JSON.stringify(body)
    }
  }
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), timeout)
  if (signal) {
    if (signal.aborted) controller.abort()
    else signal.addEventListener('abort', () => controller.abort(), { once: true })
  }
  let response
  try {
    response = await fetch(`${API_BASE}${path}`, {
      method,
      headers,
      body: payloadBody,
      signal: controller.signal,
    })
  } catch (error) {
    clearTimeout(timer)
    if (error.name === 'AbortError') throw new ApiError('请求超时，请稍后重试', 0)
    throw new ApiError('无法连接服务，请检查后端是否已启动', 0)
  }
  clearTimeout(timer)
  let json = null
  const contentType = response.headers.get('content-type') || ''
  if (contentType.includes('application/json')) {
    json = await response.json().catch(() => null)
  }
  if (!response.ok || !json || json.success === false) {
    const message = (json && json.message) || `请求失败（${response.status}）`
    if (response.status === 401 && auth) {
      localStorage.removeItem(AUTH_KEY)
      if (window.location.pathname !== '/login') {
        window.location.replace('/login?expired=1')
      }
    }
    throw new ApiError(message, response.status, json)
  }
  return json.data
}

export async function downloadBlob(path) {
  const token = readToken()
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  let response
  try {
    response = await fetch(`${API_BASE}${path}`, { headers })
  } catch {
    throw new ApiError('音频加载失败，请检查网络', 0)
  }
  if (!response.ok) throw new ApiError('音频文件暂时无法播放', response.status)
  return response.blob()
}
