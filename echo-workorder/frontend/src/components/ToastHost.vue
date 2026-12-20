<script setup>
import { CheckCircle2, CircleAlert, Info, X } from 'lucide-vue-next'
import { useToastStore } from '../stores/toast'

const toast = useToastStore()
const icons = { success: CheckCircle2, error: CircleAlert, info: Info }
</script>

<template>
  <div class="toast-host" aria-live="polite">
    <TransitionGroup name="toast">
      <div v-for="item in toast.items" :key="item.id" class="toast-item" :class="`toast-${item.type}`" role="status">
        <component :is="icons[item.type] || Info" :size="18" :stroke-width="2.1" />
        <span>{{ item.message }}</span>
        <button class="toast-close" aria-label="关闭提示" @click="toast.remove(item.id)">
          <X :size="15" />
        </button>
      </div>
    </TransitionGroup>
  </div>
</template>

<style scoped>
.toast-host {
  position: fixed;
  z-index: 200;
  top: 22px;
  right: 24px;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 10px;
  pointer-events: none;
  max-width: min(420px, calc(100vw - 32px));
}

.toast-item {
  pointer-events: auto;
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 11px 12px 11px 14px;
  min-width: 230px;
  max-width: 100%;
  border-radius: 11px;
  font-size: 13.5px;
  font-weight: 600;
  line-height: 1.5;
  color: var(--ink);
  background: var(--surface);
  border: 1px solid var(--line-strong);
  box-shadow: var(--shadow-md);
}

.toast-success { border-left: 4px solid var(--green-bright); }
.toast-success > svg { color: var(--green); flex-shrink: 0; }
.toast-error { border-left: 4px solid var(--red); }
.toast-error > svg { color: var(--red); flex-shrink: 0; }
.toast-info { border-left: 4px solid var(--amber); }
.toast-info > svg { color: var(--amber-deep); flex-shrink: 0; }

.toast-item > span {
  flex: 1;
}

.toast-close {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  border-radius: 6px;
  color: var(--muted);
}

.toast-close:hover {
  background: rgba(23, 63, 53, 0.07);
  color: var(--ink);
}

.toast-enter-active,
.toast-leave-active {
  transition: opacity 0.22s var(--ease), transform 0.22s var(--ease);
}

.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateY(-8px);
}

@media (max-width: 600px) {
  .toast-host {
    top: 12px;
    right: 12px;
    left: 12px;
    align-items: stretch;
  }
  .toast-item {
    min-width: 0;
  }
}
</style>
