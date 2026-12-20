import { defineStore } from 'pinia'

let seq = 0

export const useToastStore = defineStore('toast', {
  state: () => ({ items: [] }),
  actions: {
    push(message, type = 'success', duration = 3600) {
      const id = ++seq
      this.items.push({ id, message, type })
      window.setTimeout(() => this.remove(id), duration)
      return id
    },
    success(message) {
      return this.push(message, 'success')
    },
    error(message) {
      return this.push(message, 'error', 5000)
    },
    info(message) {
      return this.push(message, 'info')
    },
    remove(id) {
      this.items = this.items.filter((item) => item.id !== id)
    },
  },
})
