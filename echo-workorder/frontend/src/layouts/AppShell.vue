<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  Inbox,
  ChartColumn,
  AudioLines,
  ClipboardList,
  Wrench,
  LogOut,
  Menu,
  X,
  CircleHelp,
  Telescope,
  RadioTower,
  ShieldCheck,
} from 'lucide-vue-next'
import EchoLogo from '../components/EchoLogo.vue'
import { useAuthStore } from '../stores/auth'
import { useToastStore } from '../stores/toast'
import { ROLE_LABEL, initials } from '../utils/format'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const toast = useToastStore()
const mobileOpen = ref(false)
const loggingOut = ref(false)

const navByRole = {
  DISPATCHER: [
    { to: '/dispatch', label: '工单调度', icon: Inbox },
    { to: '/guardian', label: '回声值守', icon: ShieldCheck },
    { to: '/atlas', label: '回声星图', icon: Telescope },
    { to: '/insights', label: '运行分析', icon: ChartColumn },
  ],
  REPORTER: [
    { to: '/report', label: '新建报修', icon: AudioLines },
    { to: '/echo', label: '回声广场', icon: RadioTower },
    { to: '/my-tickets', label: '我的报修', icon: ClipboardList },
  ],
  TECHNICIAN: [
    { to: '/tasks', label: '我的任务', icon: Wrench },
  ],
}

const navItems = computed(() => navByRole[auth.role] || [])
const workspaceLabel = computed(() => {
  if (auth.role === 'DISPATCHER') return '调度工作区'
  if (auth.role === 'TECHNICIAN') return '现场工作区'
  return '报修工作区'
})

function isActive(item) {
  if (item.to === '/dispatch') return route.path === '/dispatch' || route.path.startsWith('/tickets/')
  if (item.to === '/my-tickets') return route.path === '/my-tickets' || route.path.startsWith('/tickets/')
  if (item.to === '/tasks') return route.path === '/tasks' || route.path.startsWith('/tickets/')
  return route.path === item.to
}

async function logout() {
  if (loggingOut.value) return
  loggingOut.value = true
  await auth.logout()
  loggingOut.value = false
  toast.info('已安全退出登录')
  router.replace('/login')
}

watch(() => route.fullPath, () => { mobileOpen.value = false })
</script>

<template>
  <div class="app-frame">
    <Transition name="scrim">
      <button v-if="mobileOpen" class="nav-scrim" aria-label="关闭导航" @click="mobileOpen = false"></button>
    </Transition>

    <aside class="side-rail" :class="{ open: mobileOpen }">
      <div class="rail-texture" aria-hidden="true"></div>
      <div class="brand-block">
        <EchoLogo :size="40" on-dark />
        <div class="brand-copy">
          <strong>回声工单</strong>
          <span>校园维修协作</span>
        </div>
        <button class="rail-close icon-btn" aria-label="关闭导航" @click="mobileOpen = false"><X :size="19" /></button>
      </div>

      <div class="rail-workspace">{{ workspaceLabel }}</div>
      <nav class="rail-nav" aria-label="主导航">
        <router-link
          v-for="item in navItems"
          :key="item.to"
          :to="item.to"
          class="rail-link"
          :class="{ active: isActive(item) }"
        >
          <component :is="item.icon" :size="19" :stroke-width="1.85" />
          <span>{{ item.label }}</span>
        </router-link>
      </nav>

      <div class="rail-spacer"></div>

      <div class="rail-help">
        <CircleHelp :size="17" :stroke-width="1.8" />
        <p>
          <template v-if="auth.role === 'DISPATCHER'">先处理高危与积压工单，再确认待验收任务。</template>
          <template v-else-if="auth.role === 'TECHNICIAN'">在现场用语音记录进展，双手留给维修。</template>
          <template v-else>先逛回声广场，也许不用再开新票；要报修就说清地点和现象。</template>
        </p>
      </div>

      <div class="rail-user">
        <div class="user-monogram">{{ initials(auth.user?.displayName) }}</div>
        <div class="user-copy">
          <strong>{{ auth.user?.displayName }}</strong>
          <span>{{ auth.user?.title || ROLE_LABEL[auth.role] }}</span>
        </div>
        <button class="rail-logout icon-btn" :disabled="loggingOut" aria-label="退出登录" title="退出登录" @click="logout">
          <LogOut :size="18" :stroke-width="1.85" />
        </button>
      </div>
    </aside>

    <div class="mobile-topbar">
      <button class="mobile-menu icon-btn" aria-label="打开导航" @click="mobileOpen = true"><Menu :size="22" /></button>
      <div class="mobile-brand"><EchoLogo :size="30" /><strong>回声工单</strong></div>
      <div class="mobile-avatar">{{ initials(auth.user?.displayName) }}</div>
    </div>

    <main class="app-main">
      <router-view v-slot="{ Component }">
        <component :is="Component" />
      </router-view>
    </main>
  </div>
</template>

<style scoped>
.app-frame {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 248px minmax(0, 1fr);
}

.side-rail {
  position: sticky;
  top: 0;
  height: 100vh;
  padding: 28px 20px 20px;
  display: flex;
  flex-direction: column;
  color: #f5efdf;
  background: var(--green-deep);
  overflow: hidden;
  z-index: 80;
}

.rail-texture {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background-image:
    radial-gradient(circle at 128% -10%, transparent 0 138px, rgba(238, 190, 110, 0.09) 139px 140px, transparent 141px 184px, rgba(238, 190, 110, 0.065) 185px 186px, transparent 187px),
    radial-gradient(rgba(255, 250, 235, 0.06) 0.7px, transparent 0.8px);
  background-size: auto, 11px 11px;
}

.brand-block {
  position: relative;
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 0 6px;
}

.brand-copy {
  display: flex;
  flex-direction: column;
  line-height: 1.3;
}

.brand-copy strong {
  font-family: var(--font-serif);
  font-size: 21px;
  letter-spacing: 0.03em;
  color: #fff8e9;
  font-weight: 700;
}

.brand-copy span {
  margin-top: 3px;
  font-size: 11.5px;
  letter-spacing: 0.12em;
  color: #b8c7bd;
}

.rail-close {
  display: none;
  margin-left: auto;
  color: #d8e2da;
}

.rail-workspace {
  position: relative;
  margin: 44px 12px 12px;
  color: #9cb2a5;
  font-size: 11.5px;
  letter-spacing: 0.12em;
  font-weight: 600;
}

.rail-nav {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.rail-link {
  display: flex;
  align-items: center;
  gap: 11px;
  min-height: 46px;
  padding: 0 14px;
  border-radius: 10px;
  font-size: 14.5px;
  font-weight: 600;
  color: #c9d6cd;
  transition: background-color 0.18s, color 0.18s;
}

.rail-link:hover {
  background: rgba(255, 249, 233, 0.075);
  color: #fff8e9;
}

.rail-link.active {
  background: #f0b45c;
  color: #18352d;
  font-weight: 700;
  box-shadow: 0 4px 0 rgba(8, 27, 22, 0.23);
}

.rail-spacer {
  flex: 1;
  min-height: 34px;
}

.rail-help {
  position: relative;
  display: flex;
  gap: 9px;
  padding: 13px 12px;
  margin-bottom: 18px;
  border-top: 1px solid rgba(246, 238, 216, 0.14);
  border-bottom: 1px solid rgba(246, 238, 216, 0.14);
  color: #b8c9bf;
}

.rail-help svg {
  flex-shrink: 0;
  margin-top: 3px;
  color: #eeb766;
}

.rail-help p {
  font-size: 12px;
  line-height: 1.75;
}

.rail-user {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 11px 8px 3px;
  border-top: 1px solid rgba(246, 238, 216, 0.14);
}

.user-monogram {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  flex-shrink: 0;
  background: #efe4cc;
  color: var(--green-deep);
  font-family: var(--font-serif);
  font-weight: 700;
  font-size: 17px;
}

.user-copy {
  display: flex;
  flex-direction: column;
  min-width: 0;
  flex: 1;
  line-height: 1.45;
}

.user-copy strong {
  font-size: 13.5px;
  color: #fff8ea;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.user-copy span {
  font-size: 11px;
  color: #a6b8ac;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.rail-logout {
  color: #b7c8bd;
  flex-shrink: 0;
}

.rail-logout:hover {
  background: rgba(245, 224, 190, 0.12);
  color: #ffe0b0;
}

.app-main {
  min-width: 0;
  min-height: 100vh;
}

.mobile-topbar,
.nav-scrim {
  display: none;
}

@media (max-width: 960px) {
  .app-frame {
    display: block;
  }

  .side-rail {
    position: fixed;
    inset: 0 auto 0 0;
    width: 260px;
    transform: translateX(-105%);
    transition: transform 0.25s var(--ease);
    box-shadow: 20px 0 60px rgba(4, 21, 17, 0.24);
  }

  .side-rail.open {
    transform: translateX(0);
  }

  .rail-close {
    display: inline-flex;
  }

  .nav-scrim {
    display: block;
    position: fixed;
    inset: 0;
    z-index: 70;
    background: rgba(12, 28, 24, 0.46);
  }

  .scrim-enter-active, .scrim-leave-active {
    transition: opacity 0.2s;
  }
  .scrim-enter-from, .scrim-leave-to {
    opacity: 0;
  }

  .mobile-topbar {
    display: flex;
    align-items: center;
    justify-content: space-between;
    height: 58px;
    padding: 0 16px;
    background: rgba(255, 253, 248, 0.94);
    border-bottom: 1px solid var(--line);
    position: sticky;
    top: 0;
    z-index: 50;
    backdrop-filter: blur(8px);
  }

  .mobile-brand {
    display: flex;
    align-items: center;
    gap: 8px;
    font-family: var(--font-serif);
    font-size: 18px;
  }

  .mobile-avatar {
    width: 32px;
    height: 32px;
    display: grid;
    place-items: center;
    border-radius: 9px;
    background: var(--green-deep);
    color: #f5d293;
    font-family: var(--font-serif);
    font-weight: 700;
  }
}
</style>
