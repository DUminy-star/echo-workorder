<script setup>
import { computed, onMounted, ref } from 'vue'
import {
  AudioLines,
  MapPin,
  UserRound,
  ShieldAlert,
  ArrowRight,
  Star,
  Clock3,
  ClipboardList,
  RotateCw,
  ChevronLeft,
  ChevronRight,
  CircleAlert,
  Inbox,
  Layers,
  Waves,
  RadioTower,
} from 'lucide-vue-next'
import StatusBadge from '../components/StatusBadge.vue'
import UrgencyLabel from '../components/UrgencyLabel.vue'
import { ticketApi, statsApi } from '../api'
import { useToastStore } from '../stores/toast'
import { categoryIcon } from '../utils/ui'
import { relativeTime, formatDateTime } from '../utils/format'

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
    { value: '', label: '全部', count: counts.total ?? null },
    { value: 'PENDING_DISPATCH', label: '待派单', count: counts.pendingDispatch ?? null },
    { value: 'PROCESSING', label: '处理中', count: counts.processing ?? null },
    { value: 'PENDING_ACCEPTANCE', label: '待验收', count: counts.pendingAcceptance ?? null },
    { value: 'CLOSED', label: '已闭环', count: counts.closed ?? null },
    { value: 'MERGED', label: '已并单', count: counts.merged ?? null },
  ]
})

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / pageSize)))
const openCount = computed(() => {
  if (!overview.value) return 0
  const o = overview.value
  return (o.pendingDispatch || 0) + (o.processing || 0) + (o.pendingAcceptance || 0)
})

async function loadOverview() {
  try {
    overview.value = await statsApi.overview()
  } catch {
    // 列表仍可独立工作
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
    loadError.value = e.message || '加载报修记录失败'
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
  if (!loadError.value) toast.success('报修记录已刷新')
}

onMounted(() => {
  loadOverview()
  fetchTickets()
})
</script>

<template>
  <div class="page-wrap my-page">
    <header class="page-head">
      <div>
        <h1 class="page-title">我的报修</h1>
        <p class="page-sub">从提交到验收，每一步进展都留在这里。需要验收的工单会排在最前面提醒你。</p>
      </div>
      <div class="page-actions">
        <router-link to="/echo" class="btn btn-secondary"><RadioTower :size="16" />逛逛回声广场</router-link>
        <button class="btn btn-secondary" type="button" :disabled="refreshing" @click="refresh">
          <RotateCw :size="16" :class="{ spin: refreshing }" />刷新
        </button>
        <router-link to="/report" class="btn btn-primary">
          <AudioLines :size="17" />新建报修
        </router-link>
      </div>
    </header>

    <div v-if="overview" class="metric-rail my-metrics">
      <div class="metric-cell">
        <div class="metric-label">我的报修</div>
        <div class="metric-value">{{ overview.total }}<small>单</small></div>
        <div class="metric-note">全部提交记录</div>
      </div>
      <div class="metric-cell">
        <div class="metric-label">正在推进</div>
        <div class="metric-value accent-green">{{ openCount }}<small>单</small></div>
        <div class="metric-note">待派单、处理中与待验收合计</div>
      </div>
      <div class="metric-cell">
        <div class="metric-label">待我验收</div>
        <div class="metric-value" :class="{ 'accent-amber': overview.pendingAcceptance > 0 }">{{ overview.pendingAcceptance }}<small>单</small></div>
        <div class="metric-note">{{ overview.pendingAcceptance > 0 ? '维修已完成，请及时确认' : '目前没有需要确认的工单' }}</div>
      </div>
      <div class="metric-cell">
        <div class="metric-label">已闭环</div>
        <div class="metric-value">{{ overview.closed }}<small>单</small></div>
        <div class="metric-note">你的平均评分 {{ overview.avgSatisfaction ? `${overview.avgSatisfaction} 星` : '—' }}</div>
      </div>
    </div>

    <section class="panel records-panel">
      <div class="records-top">
        <div class="records-title">
          <h2>报修记录</h2>
          <span v-if="!loading">{{ total }} 条</span>
        </div>
        <div class="record-tabs" role="tablist" aria-label="按状态筛选我的报修">
          <button
            v-for="tab in tabs"
            :key="tab.value"
            type="button"
            role="tab"
            class="record-tab"
            :class="{ active: statusFilter === tab.value }"
            :aria-selected="statusFilter === tab.value"
            @click="setStatus(tab.value)"
          >
            {{ tab.label }}<span v-if="tab.count !== null">{{ tab.count }}</span>
          </button>
        </div>
      </div>

      <div v-if="loading" class="records-loading">
        <div v-for="n in 4" :key="n" class="record-skeleton">
          <div class="skeleton" style="width: 36%; height: 15px;"></div>
          <div class="skeleton" style="width: 68%; height: 20px; margin-top: 12px;"></div>
          <div class="skeleton" style="width: 90%; height: 12px; margin-top: 11px;"></div>
          <div class="skeleton" style="width: 48%; height: 11px; margin-top: 20px;"></div>
        </div>
      </div>

      <div v-else-if="loadError" class="records-state">
        <div class="state-illustration error"><CircleAlert :size="29" :stroke-width="1.6" /></div>
        <h3>报修记录加载失败</h3>
        <p>{{ loadError }}</p>
        <button class="btn btn-secondary btn-sm" type="button" @click="fetchTickets">重新加载</button>
      </div>

      <div v-else-if="tickets.length === 0" class="records-state">
        <div class="state-illustration"><Inbox :size="31" :stroke-width="1.5" /></div>
        <h3>{{ statusFilter ? '这个状态下还没有报修' : '还没有报修记录' }}</h3>
        <p>{{ statusFilter ? '切换到其他状态看看，或者提交一条新的报修。' : '遇到设施故障时，点击下方按钮说出你的问题。' }}</p>
        <button v-if="statusFilter" class="btn btn-secondary btn-sm" type="button" @click="setStatus('')">查看全部报修</button>
        <router-link v-else to="/report" class="btn btn-primary btn-sm"><AudioLines :size="15" />去报修</router-link>
      </div>

      <div v-else class="record-list">
        <router-link
          v-for="ticket in tickets"
          :key="ticket.id"
          :to="`/tickets/${ticket.id}`"
          class="repair-card"
          :class="[`status-${ticket.status.toLowerCase()}`, { attention: ticket.status === 'PENDING_ACCEPTANCE' }]"
        >
          <div class="repair-rail" aria-hidden="true"></div>
          <div class="repair-main">
            <div class="repair-top">
              <StatusBadge :status="ticket.status" />
              <UrgencyLabel :urgency="ticket.urgency" />
              <span v-if="ticket.safetyFlag" class="risk-flag"><ShieldAlert :size="12" />安全风险</span>
              <span v-if="ticket.echoCount > 0" class="echo-count"><Layers :size="12" />已聚合 {{ ticket.echoCount }} 条回声</span>
              <span v-if="ticket.resonanceCount > 0" class="resonance-count"><Waves :size="12" />{{ ticket.resonanceCount }} 声共鸣</span>
              <span class="repair-number">{{ ticket.ticketNo }}</span>
            </div>
            <h3>{{ ticket.title }}</h3>
            <p class="repair-desc">{{ ticket.description }}</p>
            <div class="repair-meta">
              <span><component :is="categoryIcon(ticket.categoryCode)" :size="14" :stroke-width="1.8" />{{ ticket.categoryName }}</span>
              <span><MapPin :size="14" :stroke-width="1.8" />{{ ticket.locationName || ticket.locationText || '地点待确认' }}</span>
              <span><Clock3 :size="14" :stroke-width="1.8" />{{ relativeTime(ticket.createdAt) }}提交</span>
              <span v-if="ticket.assigneeName"><UserRound :size="14" :stroke-width="1.8" />{{ ticket.assigneeName }} 已接单</span>
            </div>
          </div>
          <div class="repair-side">
            <template v-if="ticket.status === 'PENDING_ACCEPTANCE'">
              <span class="side-hint attention-hint">维修已完成<br />等待你验收</span>
              <span class="side-action primary">去验收 <ArrowRight :size="15" /></span>
            </template>
            <template v-else-if="ticket.status === 'MERGED'">
              <span class="side-hint merged-hint">重复报修已并入<br /><strong>{{ ticket.mergedIntoNo }}</strong></span>
              <span class="side-action">查看并单去向 <ArrowRight :size="14" /></span>
            </template>
            <template v-else-if="ticket.status === 'CLOSED'">
              <span class="rating-stars" :aria-label="`${ticket.satisfaction} 星评价`">
                <Star v-for="n in 5" :key="n" :size="13" :fill="n <= ticket.satisfaction ? 'currentColor' : 'none'" :stroke-width="1.7" />
              </span>
              <span class="closed-time">{{ formatDateTime(ticket.closedAt) }} 闭环</span>
              <span class="side-action">查看记录 <ArrowRight :size="14" /></span>
            </template>
            <template v-else>
              <span class="side-hint">{{ ticket.status === 'PROCESSING' && ticket.assigneeName ? `${ticket.assigneeName} 正在处理` : '调度员正在安排' }}</span>
              <span class="side-action">查看详情 <ArrowRight :size="14" /></span>
            </template>
          </div>
        </router-link>
      </div>

      <footer v-if="!loading && !loadError && total > 0" class="records-foot">
        <span>共 {{ total }} 条 · 第 {{ page }} / {{ totalPages }} 页</span>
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
.my-page {
  max-width: 1280px;
}

.my-metrics {
  margin-bottom: 22px;
}

.records-panel {
  overflow: hidden;
}

.records-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 21px 24px 0;
  border-bottom: 1px solid var(--line);
}

.records-title {
  display: flex;
  align-items: baseline;
  gap: 9px;
  padding-bottom: 15px;
}

.records-title h2 {
  font-family: var(--font-serif);
  font-size: 22px;
  font-weight: 700;
}

.records-title span {
  font-size: 12px;
  color: var(--muted-light);
}

.record-tabs {
  display: flex;
  gap: 3px;
  overflow-x: auto;
  scrollbar-width: none;
}

.record-tabs::-webkit-scrollbar {
  display: none;
}

.record-tab {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 0 11px 15px;
  font-size: 13px;
  font-weight: 600;
  color: var(--muted);
  white-space: nowrap;
  transition: color 0.15s;
}

.record-tab:hover {
  color: var(--ink);
}

.record-tab.active {
  color: var(--green-deep);
  font-weight: 700;
}

.record-tab.active::after {
  content: "";
  position: absolute;
  left: 10px;
  right: 10px;
  bottom: -1px;
  height: 3px;
  border-radius: 3px 3px 0 0;
  background: var(--amber);
}

.record-tab span {
  display: inline-grid;
  place-items: center;
  min-width: 18px;
  height: 18px;
  padding: 0 4px;
  border-radius: 5px;
  background: #f0e9dc;
  font-size: 10.5px;
  font-weight: 650;
  color: #706a5d;
  font-variant-numeric: tabular-nums;
}

.record-tab.active span {
  background: var(--green-soft);
  color: var(--green);
}

.record-list {
  display: flex;
  flex-direction: column;
}

.repair-card {
  position: relative;
  display: grid;
  grid-template-columns: 4px minmax(0, 1fr) 165px;
  gap: 18px;
  padding: 20px 23px 20px 0;
  border-bottom: 1px solid #eee7da;
  transition: background-color 0.16s;
}

.repair-card:hover {
  background: #fcf8ef;
}

.repair-card.attention {
  background: #fdf8ef;
}

.repair-card.attention:hover {
  background: #fcf4e5;
}

.repair-rail {
  width: 4px;
  border-radius: 0 3px 3px 0;
  background: #d9d1c1;
}

.status-processing .repair-rail { background: #4d8d7a; }
.status-pending_acceptance .repair-rail { background: #e1a243; }
.status-closed .repair-rail { background: #bdc5bf; }
.status-merged .repair-rail { background: #c6a97f; }
.status-merged { background: #fbf8f2; }

.repair-top {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 7px 10px;
}

.repair-top .urgency {
  margin-left: 2px;
}

.risk-flag {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: var(--red-deep);
  background: var(--red-soft);
  padding: 1px 5px;
  border-radius: 4px;
  font-size: 10.5px;
  font-weight: 650;
  line-height: 1.55;
}

.echo-count {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: #8a5015;
  background: #f9e8cf;
  padding: 1px 5px;
  border-radius: 4px;
  font-size: 10.5px;
  font-weight: 650;
  line-height: 1.55;
}

.resonance-count {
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

.repair-number {
  margin-left: auto;
  font-family: "SFMono-Regular", Consolas, "Liberation Mono", monospace;
  color: var(--muted-light);
  font-size: 11px;
  letter-spacing: 0.01em;
}

.repair-main h3 {
  margin-top: 10px;
  font-size: 17px;
  line-height: 1.5;
  font-weight: 680;
  color: var(--ink);
  letter-spacing: -0.005em;
}

.repair-desc {
  margin-top: 5px;
  color: #5d6963;
  font-size: 13px;
  line-height: 1.75;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.repair-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px 17px;
  margin-top: 11px;
  color: var(--muted);
  font-size: 11.5px;
}

.repair-meta span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.repair-meta svg {
  color: #92968d;
}

.repair-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  justify-content: center;
  gap: 6px;
  padding-left: 15px;
  border-left: 1px solid #eee6d8;
  text-align: right;
}

.side-hint {
  color: var(--muted);
  font-size: 12px;
  line-height: 1.65;
}

.attention-hint {
  color: #8a5015;
  font-weight: 650;
}

.merged-hint {
  color: #76552f;
  line-height: 1.65;
}

.merged-hint strong {
  font-family: "SFMono-Regular", Consolas, "Liberation Mono", monospace;
  font-size: 10.5px;
  font-weight: 650;
}

.side-action {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--green);
  font-size: 12px;
  font-weight: 650;
  transition: gap 0.16s;
}

.repair-card:hover .side-action {
  gap: 7px;
}

.side-action.primary {
  color: #9a5511;
}

.rating-stars {
  display: inline-flex;
  gap: 2px;
  color: #d78b2d;
}

.closed-time {
  font-size: 11px;
  color: var(--muted-light);
}

.records-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 24px;
  font-size: 12px;
  color: var(--muted);
  background: var(--surface-soft);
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

.pager-btn:hover:not(:disabled) {
  background: var(--green-wash);
  border-color: #b7cdbf;
  color: var(--green-deep);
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

.records-loading {
  padding: 0 24px;
}

.record-skeleton {
  padding: 23px 0;
  border-bottom: 1px solid #eee7da;
}

.records-state {
  padding: 62px 24px 68px;
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
}

.state-illustration {
  width: 64px;
  height: 64px;
  display: grid;
  place-items: center;
  border-radius: 18px;
  background: var(--green-wash);
  border: 1px solid #d7e4dc;
  color: #6a8478;
  margin-bottom: 16px;
}

.state-illustration.error {
  background: var(--red-soft);
  border-color: #efc9bc;
  color: var(--red);
}

.records-state h3 {
  font-family: var(--font-serif);
  font-size: 20px;
  font-weight: 700;
}

.records-state p {
  margin-top: 5px;
  color: var(--muted);
  font-size: 13px;
  line-height: 1.8;
}

.records-state .btn {
  margin-top: 16px;
}

@media (max-width: 1040px) {
  .records-top {
    flex-direction: column;
    align-items: stretch;
    gap: 0;
    padding-bottom: 0;
  }
  .records-title {
    padding-bottom: 0;
  }
  .record-tabs {
    margin-top: 6px;
  }
  .record-tab {
    padding-top: 12px;
  }
}

@media (max-width: 760px) {
  .my-page .page-actions .btn-secondary {
    display: none;
  }
  .repair-card {
    grid-template-columns: 3px minmax(0, 1fr);
    gap: 12px;
    padding: 17px 15px 17px 0;
  }
  .repair-number {
    margin-left: 0;
    flex-basis: 100%;
  }
  .repair-side {
    grid-column: 2 / 3;
    flex-direction: row;
    align-items: center;
    justify-content: space-between;
    padding: 9px 0 0;
    margin-top: 4px;
    border-left: 0;
    border-top: 1px dashed #e8decd;
    text-align: left;
  }
  .repair-side .rating-stars {
    order: 0;
  }
  .records-top {
    padding-left: 16px;
    padding-right: 16px;
  }
  .records-foot {
    padding-left: 16px;
    padding-right: 16px;
  }
}
</style>
