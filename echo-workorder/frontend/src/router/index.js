import { createRouter, createWebHistory } from 'vue-router'
import { createPinia } from 'pinia'
import { useAuthStore } from '../stores/auth'

import LoginView from '../views/LoginView.vue'
import AppShell from '../layouts/AppShell.vue'
import DispatcherWorkbench from '../views/DispatcherWorkbench.vue'
import ReporterNew from '../views/ReporterNew.vue'
import MyTickets from '../views/MyTickets.vue'
import TechnicianTasks from '../views/TechnicianTasks.vue'
import TicketDetail from '../views/TicketDetail.vue'
import InsightsView from '../views/InsightsView.vue'
import EchoPlazaView from '../views/EchoPlazaView.vue'
import EchoAtlasView from '../views/EchoAtlasView.vue'
import EchoGuardianView from '../views/EchoGuardianView.vue'
import NotFoundView from '../views/NotFoundView.vue'

const pinia = createPinia()

const routes = [
  {
    path: '/login',
    name: 'login',
    component: LoginView,
    meta: { public: true, title: '登录 · 回声工单' },
  },
  {
    path: '/',
    component: AppShell,
    meta: { requiresAuth: true },
    children: [
      {
        path: 'dispatch',
        name: 'dispatch',
        component: DispatcherWorkbench,
        meta: { title: '工单调度 · 回声工单', roles: ['DISPATCHER'] },
      },
      {
        path: 'insights',
        name: 'insights',
        component: InsightsView,
        meta: { title: '运行分析 · 回声工单', roles: ['DISPATCHER'] },
      },
      {
        path: 'atlas',
        name: 'echo-atlas',
        component: EchoAtlasView,
        meta: { title: '回声星图 · 回声工单', roles: ['DISPATCHER'] },
      },
      {
        path: 'guardian',
        name: 'echo-guardian',
        component: EchoGuardianView,
        meta: { title: '回声值守台 · 回声工单', roles: ['DISPATCHER'] },
      },
      {
        path: 'report',
        name: 'report',
        component: ReporterNew,
        meta: { title: '新建报修 · 回声工单', roles: ['REPORTER'] },
      },
      {
        path: 'my-tickets',
        name: 'my-tickets',
        component: MyTickets,
        meta: { title: '我的报修 · 回声工单', roles: ['REPORTER'] },
      },
      {
        path: 'echo',
        name: 'echo-plaza',
        component: EchoPlazaView,
        meta: { title: '回声广场 · 回声工单', roles: ['REPORTER'] },
      },
      {
        path: 'tasks',
        name: 'tasks',
        component: TechnicianTasks,
        meta: { title: '我的任务 · 回声工单', roles: ['TECHNICIAN'] },
      },
      {
        path: 'tickets/:id',
        name: 'ticket-detail',
        component: TicketDetail,
        meta: { title: '工单详情 · 回声工单' },
      },
      {
        path: ':pathMatch(.*)*',
        name: 'not-found',
        component: NotFoundView,
        meta: { title: '页面未找到 · 回声工单' },
      },
    ],
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior() {
    return { top: 0 }
  },
})

router.beforeEach((to) => {
  const auth = useAuthStore(pinia)
  if (to.path === '/') {
    return auth.isLoggedIn ? auth.homePath : '/login'
  }
  if (to.meta.public) {
    if (to.path === '/login' && auth.isLoggedIn) return auth.homePath
    return true
  }
  if (to.meta.requiresAuth && !auth.isLoggedIn) {
    return { path: '/login', query: to.fullPath && to.fullPath !== '/' ? { redirect: to.fullPath } : {} }
  }
  if (to.meta.roles && !to.meta.roles.includes(auth.role)) {
    return auth.homePath
  }
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title || '回声工单 · 校园维修协作'
})

export { pinia }
export default router
