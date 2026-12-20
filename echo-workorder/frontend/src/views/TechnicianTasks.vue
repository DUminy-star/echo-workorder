<script setup>
import { computed, onMounted, ref } from 'vue'
import {
  RotateCw,
  MapPin,
  Clock3,
  ShieldAlert,
  ArrowUpRight,
  Wrench,
  CheckCircle2,
  Star,
  CircleAlert,
  ChevronLeft,
  ChevronRight,
  Hammer,
  Layers,
  Waves,
} from 'lucide-vue-next'
import StatusBadge from '../components/StatusBadge.vue'
import UrgencyLabel from '../components/UrgencyLabel.vue'
import { ticketApi, statsApi } from '../api'
import { useAuthStore } from '../stores/auth'
import { useToastStore } from '../stores/toast'
import { categoryIcon } from '../utils/ui'
import { greeting, relativeTime, formatDateTime } from '../utils/format'

const auth = useAuthStore()
const toast = useToastStore()
const overview = ref(null)
const tickets = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = 8
const loading = ref(true)
const loadError = ref('')
const refreshing = ref(false)
const statusFilter = ref('')

const tabs = computed(() => {
  const counts = overview.value || {}
  return [
    { value: '', label: '全部任务', count: counts.total ?? null },
    { value: 'PROCESSING', label: '处理中', count: counts.processing ?? null },
    { value: 'PENDING_ACCEPTANCE', label: '待验收', count: counts.pendingAcceptance ?? null },
    { value: 'CLOSED', label: '已闭环', count: counts.closed ?? null },
  ]
})

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / pageSize)))

async function loadOverview() {
  try {
    overview.value = await statsApi.overview()
  } catch {
    // 列表可独立工作
  }
}

async function fetchTickets() {
  loading.value = true
  loadError.value = ''
  try {
    const data = await ticketApi.list({ status: statusFilter.value, page: page.value, size: pageSize })
    tickets.value = data.items || []
    total.value = data.total || 0
    if (page.value > 1 && tickets.value.length === 0 && total.value > 0) {
      page.value = Math.max(1, data.totalPages || 1)
      await fetchTickets()
    }
  } catch (e) {
    loadError.value = e.message || '任务加载失败'
    tickets.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function setStatus(value) {
  if (statusFilter.value === value) return
  statusFilter.value = value
  page.value = 1
  fetchTickets()
}

function goPage(target) {
  const next = Math.min(totalPages.value, Math.max(1, target))
  if (next === page.value) return
  page.value = next
  fetchTickets()
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

async function refresh() {
  if (refreshing.value) return
  refreshing.value = true
  await Promise.all([loadOverview(), fetchTickets()])
  refreshing.value = false
  if (!loadError.value) toast.success('任务已刷新')
}

function ctaLabel(status) {
  if (status === 'PROCESSING') return '继续处理'
  if (status === 'PENDING_ACCEPTANCE') return '查看完成记录'
  if (status === 'CLOSED') return '查看处理档案'
  return '查看任务'
}

onMounted(() => {
  loadOverview()
  fetchTickets()
})
</script>

<template>
  <div class="page-wrap task-page">
    <header class="page-head">
      <div>
        <h1 class="page-title">我的任务</h1>
        <p class="page-sub">
          {{ greeting() }}，{{ auth.user?.displayName }}。处理中的任务排在前面，到现场后可以用语音直接记录进展。
        </p>
      </div>
      <div class="page-actions">
        <button class="btn btn-secondary" type="button" :disabled="refreshing" @click="refresh">
          <RotateCw :size="16" :class="{ spin: refreshing }" />刷新任务
        </button>
      </div>
    </header>

    <div v-if="overview" class="metric-rail task-metrics">
      <div class="metric-cell">
        <div class="metric-label">处理中</div>
        <div class="metric-value accent-green">{{ overview.processing }}<small>单</small></div>
        <div class="metric-note">{{ overview.processing > 0 ? '已派给你，等待现场处理' : '目前没有在办任务' }}</div>
      </div>
      <div class="metric-cell">
        <div class="metric-label">待报修人验收</div>
        <div class="metric-value">{{ overview.pendingAcceptance }}<small>单</small></div>
        <div class="metric-note">已完成维修，等待确认</div>
      </div>
      <div class="metric-cell">
        <div class="metric-label">累计已闭环</div>
        <div class="metric-value">{{ overview.closed }}<small>单</small></div>
        <div class="metric-note">由你负责并完成验收</div>
      </div>
      <div class="metric-cell">
        <div class="metric-label">我的验收评分</div>
        <div class="metric-value">{{ overview.avgSatisfaction ? overview.avgSatisfaction : '—' }}<small v-if="overview.avgSatisfaction">/ 5 星</small></div>
        <div class="metric-note">来自报修人的真实评价</div>
      </div>
    </div>

    <section class="task-board">
      <div class="task-toolbar">
        <div class="task-tabs" role="tablist" aria-label="按状态筛选我的任务">
          <button
            v-for="tab in tabs"
            :key="tab.value"
            type="button"
            role="tab"
            class="task-tab"
            :class="{ active: statusFilter === tab.value }"
            :aria-selected="statusFilter === tab.value"
            @click="setStatus(tab.value)"
          >
            {{ tab.label }}<span v-if="tab.count !== null">{{ tab.count }}</span>
          </button>
        </div>
        <span v-if="!loading" class="task-count">当前筛选 {{ total }} 条</span>
      </div>

      <div v-if="loading" class="task-grid">
        <div v-for="n in 4" :key="n" class="panel task-skeleton">
          <div style="display: flex; justify-content: space-between;">
            <div class="skeleton" style="width: 76px; height: 20px;"></div>
            <div class="skeleton" style="width: 64px; height: 24px;"></div>
          </div>
          <div class="skeleton" style="width: 68%; height: 21px; margin-top: 19px;"></div>
          <div class="skeleton" style="width: 94%; height: 12px; margin-top: 13px;"></div>
          <div class="skeleton" style="width: 78%; height: 12px; margin-top: 8px;"></div>
          <div class="skeleton" style="width: 48%; height: 12px; margin-top: 28px;"></div>
        </div>
      </div>

      <div v-else-if="loadError" class="panel task-state">
        <div class="state-icon error"><CircleAlert :size="29" :stroke-width="1.6" /></div>
        <h3>任务加载失败</h3>
        <p>{{ loadError }}</p>
        <button class="btn btn-secondary btn-sm" type="button" @click="fetchTickets">重新加载</button>
      </div>

      <div v-else-if="tickets.length === 0" class="panel task-state">
        <div class="state-icon"><Hammer :size="30" :stroke-width="1.5" /></div>
        <h3>{{ statusFilter ? '这个状态下还没有任务' : '很好，现在没有任务压在你手上' }}</h3>
        <p>{{ statusFilter ? '切换到其他状态看看。' : '调度员派单后，任务会第一时间出现在这里。' }}</p>
        <button v-if="statusFilter" class="btn btn-secondary btn-sm" type="button" @click="setStatus('')">查看全部任务</button>
      </div>

      <div v-else class="task-grid">
        <router-link
          v-for="ticket in tickets"
          :key="ticket.id"
          :to="`/tickets/${ticket.id}`"
          class="panel task-card"
          :class="[`task-${ticket.urgency.toLowerCase()}`, `task-status-${ticket.status.toLowerCase()}`, { urgent: ticket.urgency === 'CRITICAL' || ticket.urgency === 'HIGH' }]"
        >
          <div class="task-top">
            <div class="task-labels">
              <UrgencyLabel :urgency="ticket.urgency" />
              <span v-if="ticket.safetyFlag" class="safety-label"><ShieldAlert :size="12" />安全风险</span>
              <span v-if="ticket.echoCount > 0" class="echo-label"><Layers :size="12" />已聚合 {{ ticket.echoCount }} 条回声</span>
              <span v-if="ticket.resonanceCount > 0" class="resonance-label"><Waves :size="12" />{{ ticket.resonanceCount }} 声共鸣</span>
            </div>
            <StatusBadge :status="ticket.status" />
          </div>
          <div class="task-title-wrap">
            <div class="task-category-icon"><component :is="categoryIcon(ticket.categoryCode)" :size="20" :stroke-width="1.7" /></div>
            <h2>{{ ticket.title }}</h2>
          </div>
          <p class="task-desc">{{ ticket.description }}</p>
          <div class="task-location">
            <MapPin :size="15" :stroke-width="1.8" />
            <span>{{ ticket.locationName || ticket.locationText || '地点待确认' }}</span>
          </div>
          <div class="task-foot">
            <div class="task-time">
              <template v-if="ticket.status === 'PROCESSING'">
                <Clock3 :size="14" :stroke-width="1.8" /><span>{{ relativeTime(ticket.createdAt) }}报修 · 请尽快响应</span>
              </template>
              <template v-else-if="ticket.status === 'PENDING_ACCEPTANCE'">
                <CheckCircle2 :size="14" :stroke-width="1.8" /><span>{{ formatDateTime(ticket.resolvedAt) }} 已提交完成</span>
              </template>
              <template v-else-if="ticket.status === 'CLOSED'">
                <Star :size="14" :stroke-width="1.8" /><span>{{ ticket.satisfaction }} 星验收 · {{ formatDateTime(ticket.closedAt) }}</span>
              </template>
              <template v-else>
                <Clock3 :size="14" :stroke-width="1.8" /><span>{{ relativeTime(ticket.createdAt) }}报修</span>
              </template>
            </div>
            <span class="task-cta" :class="{ active: ticket.status === 'PROCESSING' }">
              {{ ctaLabel(ticket.status) }}<ArrowUpRight :size="16" />
            </span>
          </div>
        </router-link>
      </div>

      <footer v-if="!loading && !loadError && total > 0 && totalPages > 1" class="task-foot-nav">
        <span>第 {{ page }} / {{ totalPages }} 页</span>
        <div class="pager">
          <button class="pager-btn" type="button" :disabled="page <= 1" aria-label="上一页" @click="goPage(page - 1)"><ChevronLeft :size="16" /></button>
          <span class="pager-current">{{ page }}</span>
          <button class="pager-btn" type="button" :disabled="page >= totalPages" aria-label="下一页" @click="goPage(page + 1)"><ChevronRight :size="16" /></button>
        </div>
      </footer>
    </section>
  </div>
</template>

<style scoped>
.task-page {
  max-width: 1280px;
}

.task-metrics {
  margin-bottom: 24px;
}

.task-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 15px;
}

.task-tabs {
  display: flex;
  gap: 4px;
  overflow-x: auto;
  scrollbar-width: none;
}

.task-tabs::-webkit-scrollbar {
  display: none;
}

.task-tab {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 36px;
  padding: 0 13px;
  border-radius: 9px;
  color: var(--muted);
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
  border: 1px solid transparent;
  transition: background-color 0.15s, color 0.15s, border-color 0.15s;
}

.task-tab:hover {
  color: var(--ink);
  background: rgba(255, 253, 248, 0.65);
}

.task-tab.active {
  color: var(--green-deep);
  background: var(--surface);
  border-color: var(--line);
  box-shadow: var(--shadow-xs);
  font-weight: 700;
}

.task-tab span {
  display: inline-grid;
  place-items: center;
  min-width: 19px;
  height: 19px;
  padding: 0 4px;
  border-radius: 5px;
  background: #eae2d4;
  color: #746b5a;
  font-size: 10.5px;
}

.task-tab.active span {
  background: var(--green-soft);
  color: var(--green);
}

.task-count {
  flex-shrink: 0;
  color: var(--muted-light);
  font-size: 12px;
}

.task-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 17px;
}

.task-card {
  position: relative;
  display: flex;
  flex-direction: column;
  padding: 20px 21px 17px;
  overflow: hidden;
  transition: border-color 0.17s, box-shadow 0.17s, background-color 0.17s;
}

.task-card::before {
  content: "";
  position: absolute;
  inset: 0 0 auto 0;
  height: 3px;
  background: #d8cfbe;
}

.task-card.task-high::before { background: #d4863a; }
.task-card.task-critical::before { background: var(--red); }
.task-card.task-status-processing::before { background: var(--green-bright); }
.task-card.task-status-pending_acceptance::before { background: #dca14a; }
.task-card.task-status-closed::before { background: #b9c0ba; }

.task-card:hover {
  border-color: #c8bba5;
  box-shadow: var(--shadow-sm);
  background: #fffefa;
}

.task-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.task-labels {
  display: flex;
  align-items: center;
  gap: 8px;
}

.safety-label {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: 10.5px;
  font-weight: 650;
  color: var(--red-deep);
  background: var(--red-soft);
  padding: 1px 5px;
  border-radius: 4px;
  line-height: 1.55;
}

.echo-label {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: #87511a;
  background: #f9e8cf;
  padding: 1px 5px;
  border-radius: 4px;
  font-size: 10.5px;
  font-weight: 650;
  line-height: 1.55;
}

.resonance-label {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: #984c3e;
  background: #fbe5da;
  padding: 1px 5px;
  border-radius: 4px;
  font-size: 10.5px;
  font-weight: 650;
  line-height: 1.55;
}

.task-title-wrap {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  margin-top: 14px;
}

.task-category-icon {
  flex-shrink: 0;
  width: 30px;
  height: 30px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  background: #f4eddf;
  color: #796a51;
  margin-top: 1px;
}

.task-title-wrap h2 {
  font-size: 18px;
  line-height: 1.5;
  font-weight: 680;
  color: var(--ink);
  letter-spacing: -0.005em;
}

.task-desc {
  margin-top: 9px;
  color: #58665f;
  font-size: 13px;
  line-height: 1.8;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 46px;
}

.task-location {
  display: flex;
  align-items: center;
  gap: 5px;
  margin-top: 13px;
  color: #435b52;
  font-size: 12.5px;
  font-weight: 600;
}

.task-location svg {
  color: var(--amber-deep);
  flex-shrink: 0;
}

.task-location span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.task-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: 17px;
  padding-top: 13px;
  border-top: 1px solid #eee7d9;
}

.task-time {
  display: flex;
  align-items: center;
  gap: 5px;
  color: var(--muted);
  font-size: 11.5px;
  min-width: 0;
}

.task-time span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.task-time svg {
  flex-shrink: 0;
  color: #92968d;
}

.task-cta {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: var(--green);
  font-size: 12.5px;
  font-weight: 650;
}

.task-cta.active {
  height: 31px;
  padding: 0 10px;
  border-radius: 8px;
  color: #fff8e9;
  background: var(--green-deep);
}

.task-card:hover .task-cta:not(.active) {
  text-decoration: underline;
  text-underline-offset: 3px;
}

.task-card.task-status-closed {
  background: #fbf9f3;
}

.task-card.task-status-closed .task-title-wrap h2 {
  color: #4f5c56;
}

.task-skeleton {
  padding: 22px;
  min-height: 237px;
}

.task-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  padding: 60px 24px 64px;
  background: var(--surface);
}

.state-icon {
  width: 64px;
  height: 64px;
  display: grid;
  place-items: center;
  border-radius: 18px;
  color: #6a8478;
  background: var(--green-wash);
  border: 1px solid #d7e4dc;
  margin-bottom: 15px;
}

.state-icon.error {
  color: var(--red);
  background: var(--red-soft);
  border-color: #efc9bc;
}

.task-state h3 {
  font-family: var(--font-serif);
  font-size: 21px;
  font-weight: 700;
}

.task-state p {
  margin-top: 5px;
  color: var(--muted);
  font-size: 13px;
}

.task-state .btn {
  margin-top: 16px;
}

.task-foot-nav {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 20px;
  color: var(--muted);
  font-size: 12px;
}

.pager {
  display: flex;
  align-items: center;
  gap: 5px;
}

.pager-btn {
  width: 30px;
  height: 30px;
  display: grid;
  place-items: center;
  border: 1px solid var(--line-strong);
  border-radius: 8px;
  background: var(--surface);
  color: var(--ink-soft);
}

.pager-btn:disabled {
  opacity: 0.4;
}

.pager-current {
  display: grid;
  place-items: center;
  min-width: 30px;
  height: 30px;
  border-radius: 8px;
  background: var(--green-deep);
  color: #fff8e9;
  font-size: 12px;
  font-weight: 650;
}

@media (max-width: 1040px) {
  .task-grid {
    grid-template-columns: 1fr;
  }
  .task-desc {
    min-height: 0;
  }
}

@media (max-width: 760px) {
  .task-toolbar {
    flex-direction: column;
    align-items: flex-start;
    gap: 8px;
  }
  .task-card {
    padding: 18px 16px 15px;
  }
  .task-foot {
    align-items: flex-end;
  }
  .task-page .page-head {
    flex-direction: row;
    align-items: flex-end;
  }
  .task-page .page-sub {
    display: none;
  }
}
</style>
