import { defineStore } from 'pinia'
import { authApi } from '../api'
import { AUTH_KEY } from '../api/http'

function readAuth() {
  try {
    const data = JSON.parse(localStorage.getItem(AUTH_KEY) || 'null')
    if (data && data.token && data.user) return data
  } catch {
    // ignore corrupted local storage
  }
  return { token: null, user: null }
}

export const useAuthStore = defineStore('auth', {
  state: () => ({ ...readAuth(), bootstrapped: false }),
  getters: {
    isLoggedIn: (state) => Boolean(state.token && state.user),
    role: (state) => state.user?.role || '',
    homePath: (state) => {
      if (state.user?.role === 'DISPATCHER') return '/dispatch'
      if (state.user?.role === 'TECHNICIAN') return '/tasks'
      return '/report'
    },
  },
  actions: {
    persist() {
      localStorage.setItem(AUTH_KEY, JSON.stringify({ token: this.token, user: this.user }))
    },
    async login(payload) {
      const data = await authApi.login(payload)
      this.token = data.token
      this.user = data.user
      this.persist()
      return data.user
    },
    async refreshMe() {
      if (!this.token) return
      try {
        const user = await authApi.me()
        this.user = user
        this.persist()
      } catch {
        this.clear()
      }
    },
    async logout() {
      try {
        if (this.token) await authApi.logout()
      } catch {
        // local logout should still finish
      }
      this.clear()
    },
    clear() {
      this.token = null
      this.user = null
      localStorage.removeItem(AUTH_KEY)
    },
  },
})
