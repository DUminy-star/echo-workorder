<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  Search,
  X,
  RotateCw,
  ShieldAlert,
  Hash,
  UserRound,
  Clock3,
  ChevronRight,
  ChevronLeft,
  Inbox,
  ArrowUpRight,
  UsersRound,
  SearchX,
  Layers,
  Waves,
  Telescope,
  FileText,
  ShieldCheck,
} from 'lucide-vue-next'
import StatusBadge from '../components/StatusBadge.vue'
import UrgencyLabel from '../components/UrgencyLabel.vue'
import { ticketApi, statsApi, metaApi } from '../api'
import { slaInfo } from '../utils/sla'
import { useAuthStore } from '../stores/auth'
import { useToastStore } from '../stores/toast'
import {
  STATUS_ORDER,
  STATUS_META,
  URGENCY_META,
  todayHeading,
  greeting,
  relativeTime,
  initials,
  formatMinutes,
} from '../utils/format'

const router = useRouter()
const auth = useAuthStore()
const toast = useToastStore()

const overview = ref(null)
const insights = ref(null)
const tickets = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = 8
const loading = ref(true)
const loadError = ref('')
const summaryError = ref('')
const refreshing = ref(false)
const categories = ref([])
const keywordInput = ref('')
const filters = reactive({ status: '', urgency: '', categoryId: '', keyword: '' })
let searchTimer = null
const slaNow = ref(Date.now())
let slaTimer = null

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / pageSize)))
const hasFilter = computed(() => Boolean(filters.status || filters.urgency || filters.categoryId || filters.keyword))
const dateLine = todayHeading()

const statusTabs = computed(() => {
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

const technicians = computed(() => insights.value?.technicians || [])
const maxLoad = computed(() => Math.max(1, ...technicians.value.map((t) => Number(t.activeCount || 0))))

async function loadSummary() {
  summaryError.value = ''
  try {
    const [ov, ins] = await Promise.all([statsApi.overview(), statsApi.insights()])
    overview.value = ov
    insights.value = ins
  } catch (e) {
    summaryError.value = e.message || '概况加载失败'
  }
}

async function fetchTickets() {
  loading.value = true
  loadError.value = ''
  try {
    const data = await ticketApi.list({
      status: filters.status,
      urgency: filters.urgency,
      categoryId: filters.categoryId,
      keyword: filters.keyword,
      page: page.value,
      size: pageSize,
    })
    tickets.value = data.items || []
    total.value = data.total || 0
    if (page.value > 1 && tickets.value.length === 0 && data.total > 0) {
      page.value = Math.max(1, data.totalPages || 1)
      await fetchTickets()
    }
  } catch (e) {
    loadError.value = e.message || '工单加载失败'
    tickets.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

async function refreshAll() {
  if (refreshing.value) return
  refreshing.value = true
  await Promise.all([loadSummary(), fetchTickets()])
  refreshing.value = false
  if (!loadError.value && !summaryError.value) toast.success('队列与概况已刷新')
}

function setStatus(value) {
  if (filters.status === value) return
  filters.status = value
  page.value = 1
  fetchTickets()
}

function applySelectFilter() {
  page.value = 1
  fetchTickets()
}

function onKeywordInput() {
  if (searchTimer) window.clearTimeout(searchTimer)
  searchTimer = window.setTimeout(() => {
    filters.keyword = keywordInput.value.trim()
    page.value = 1
    fetchTickets()
  }, 350)
}

function clearFilters() {
  if (searchTimer) window.clearTimeout(searchTimer)
  keywordInput.value = ''
  filters.status = ''
  filters.urgency = ''
  filters.categoryId = ''
  filters.keyword = ''
  page.value = 1
  fetchTickets()
}

function showPendingRisk() {
  keywordInput.value = ''
  filters.keyword = ''
  filters.categoryId = ''
  filters.urgency = ''
  filters.status = 'PENDING_DISPATCH'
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

function assigneeLabel(ticket) {
  if (ticket.status === 'MERGED') return ticket.mergedIntoNo ? `并入 ${ticket.mergedIntoNo}` : '已并入主工单'
  if (ticket.assigneeName) return `${ticket.assigneeName} 处理`
  return '等待分配'
}

onMounted(async () => {
  slaTimer = window.setInterval(() => { slaNow.value = Date.now() }, 30000)
  loadSummary()
  fetchTickets()
  try {
    const meta = await metaApi.get()
    categories.value = meta.categories || []
  } catch {
    // 筛选字典加载失败不阻塞主队列
  }
})

onBeforeUnmount(() => {
  if (searchTimer) window.clearTimeout(searchTimer)
  if (slaTimer) window.clearInterval(slaTimer)
})
</script>

<template>
  <div class="page-wrap dispatch-page">
    <header class="page-head">
      <div>
        <h1 class="page-title">工单调度</h1>
        <p class="page-sub">
          {{ greeting() }}，{{ auth.user?.displayName }}。{{ dateLine }}，这里每一条都来自真实的报修记录。
        </p>
      </div>
      <div class="page-actions">
        <router-link to="/guardian" class="btn btn-secondary"><ShieldCheck :size="16" />回声值守台</router-link>
        <router-link to="/atlas" class="btn btn-secondary"><Telescope :size="16" />打开回声星图</router-link>
        <router-link to="/insights?brief=1" class="btn btn-accent"><FileText :size="16" />值班交接</router-link>
        <button class="btn btn-secondary" type="button" :disabled="refreshing" @click="refreshAll">
          <RotateCw :size="16" :class="{ spin: refreshing }" />
          {{ refreshing ? '刷新中' : '刷新队列' }}
        </button>
      </div>
    </header>

    <div v-if="overview" class="risk-banner" :class="{ calm: overview.unassignedRisk === 0 && overview.highRiskOpen === 0 }">
      <div class="risk-icon">
        <ShieldAlert v-if="overview.highRiskOpen > 0" :size="19" :stroke-width="1.9" />
        <svg v-else width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M20 6 9 17l-5-5"/></svg>
      </div>
      <p v-if="overview.highRiskOpen > 0">
        当前有 <strong>{{ overview.highRiskOpen }}</strong> 单高危或紧急工单尚未闭环<span v-if="overview.unassignedRisk > 0">，其中 <strong>{{ overview.unassignedRisk }}</strong> 单仍在等待派单</span>。
      </p>
      <p v-else>当前没有未闭环的高危或紧急工单，队列运行平稳。</p>
      <button v-if="overview.unassignedRisk > 0" class="risk-action" type="button" @click="showPendingRisk">
        查看待派单 <ArrowUpRight :size="15" />
      </button>
    </div>

    <div v-if="overview" class="metric-rail dispatch-metrics">
      <div class="metric-cell">
        <div class="metric-label">待派单</div>
        <div class="metric-value" :class="{ 'accent-amber': overview.unassignedRisk > 0 }">
          {{ overview.pendingDispatch }}<small>单</small>
        </div>
        <div class="metric-note">{{ overview.unassignedRisk > 0 ? `其中 ${overview.unassignedRisk} 单为高危／紧急` : '暂无未派的高危工单' }}</div>
      </div>
      <div class="metric-cell">
        <div class="metric-label">现场处理中</div>
        <div class="metric-value accent-green">{{ overview.processing }}<small>单</small></div>
        <div class="metric-note">维修人员已接单跟进</div>
      </div>
      <div class="metric-cell">
        <div class="metric-label">待验收</div>
        <div class="metric-value">{{ overview.pendingAcceptance }}<small>单</small></div>
        <div class="metric-note">等待报修人确认结果</div>
      </div>
      <div class="metric-cell">
        <div class="metric-label">今日新增</div>
        <div class="metric-value">{{ overview.newToday }}<small>单</small></div>
        <div class="metric-note">今日已闭环 {{ overview.closedToday }} 单</div>
      </div>
    </div>
    <div v-else-if="summaryError" class="summary-error">
      概况暂时没有加载出来：{{ summaryError }}
      <button class="link-inline" type="button" @click="loadSummary">重试</button>
    </div>

    <div class="workbench-grid">
      <section class="panel queue-panel" aria-label="工单队列">
        <div class="queue-top">
          <div class="queue-heading">
            <h2>工单队列</h2>
            <span v-if="!loading" class="queue-total">{{ total }} 条记录</span>
          </div>
          <div class="status-tabs" role="tablist" aria-label="按状态筛选">
            <button
              v-for="tab in statusTabs"
              :key="tab.value"
              type="button"
              role="tab"
              class="status-tab"
              :class="{ active: filters.status === tab.value }"
              :aria-selected="filters.status === tab.value"
              @click="setStatus(tab.value)"
            >
              {{ tab.label }}<span v-if="tab.count !== null" class="tab-count">{{ tab.count }}</span>
            </button>
          </div>
        </div>

        <div class="filter-row">
          <div class="search-box">
            <Search :size="17" :stroke-width="1.8" />
            <input
              v-model="keywordInput"
              type="search"
              placeholder="搜索工单号、标题、地点或现象"
              aria-label="搜索工单"
              @input="onKeywordInput"
            />
            <button v-if="keywordInput" class="clear-search" type="button" aria-label="清空搜索" @click="keywordInput = ''; onKeywordInput()">
              <X :size="15" />
            </button>
          </div>
          <div class="select-wrap compact-select">
            <select v-model="filters.urgency" class="select" aria-label="按紧急程度筛选" @change="applySelectFilter">
              <option value="">全部紧急程度</option>
              <option v-for="u in ['CRITICAL', 'HIGH', 'NORMAL', 'LOW']" :key="u" :value="u">{{ URGENCY_META[u].label }}优先级</option>
            </select>
            <ChevronRight :size="15" class="select-chevron" :style="{ rotate: '90deg' }" />
          </div>
          <div class="select-wrap compact-select">
            <select v-model="filters.categoryId" class="select" aria-label="按故障类型筛选" @change="applySelectFilter">
              <option value="">全部故障类型</option>
              <option v-for="c in categories" :key="c.id" :value="c.id">{{ c.name }}</option>
            </select>
            <ChevronRight :size="15" class="select-chevron" :style="{ rotate: '90deg' }" />
          </div>
          <button v-if="hasFilter" class="btn btn-ghost btn-sm clear-filter" type="button" @click="clearFilters">
            <X :size="14" />清除筛选
          </button>
        </div>

        <div v-if="loading" class="queue-loading" aria-label="正在加载工单">
          <div v-for="n in 5" :key="n" class="queue-skel">
            <div class="skeleton" style="width: 54px; height: 22px;"></div>
            <div class="skel-lines">
              <div class="skeleton" :style="{ width: `${48 + n * 6}%`, height: '18px' }"></div>
              <div class="skeleton" :style="{ width: `${70 - n * 3}%`, height: '12px' }"></div>
              <div class="skeleton" style="width: 42%; height: 11px;"></div>
            </div>
            <div class="skeleton" style="width: 69px; height: 26px;"></div>
          </div>
        </div>

        <div v-else-if="loadError" class="queue-state">
          <div class="state-icon error"><SearchX :size="28" :stroke-width="1.6" /></div>
          <h3>工单队列加载失败</h3>
          <p>{{ loadError }}</p>
          <button class="btn btn-secondary btn-sm" type="button" @click="fetchTickets">重新加载</button>
        </div>

        <div v-else-if="tickets.length === 0" class="queue-state">
          <div class="state-icon"><Inbox :size="30" :stroke-width="1.5" /></div>
          <h3>{{ hasFilter ? '没有找到符合条件的工单' : '队列暂时是空的' }}</h3>
          <p>{{ hasFilter ? '换一个关键词或清除筛选条件再试试。' : '新的报修提交后会立即出现在这里。' }}</p>
          <button v-if="hasFilter" class="btn btn-secondary btn-sm" type="button" @click="clearFilters">清除筛选条件</button>
        </div>

        <div v-else class="queue-list">
          <router-link
            v-for="ticket in tickets"
            :key="ticket.id"
            :to="`/tickets/${ticket.id}`"
            class="queue-row"
            :class="ticket.status === 'MERGED' ? 'row-merged' : `row-${ticket.urgency}`"
          >
            <div class="row-urgency">
              <span v-if="ticket.status === 'MERGED'" class="echo-ticket-mark"><Layers :size="13" />回声票</span>
              <UrgencyLabel v-else :urgency="ticket.urgency" />
            </div>
            <div class="row-main">
              <div class="row-title-line">
                <h3>{{ ticket.title }}</h3>
                <span v-if="ticket.safetyFlag" class="safety-mark"><ShieldAlert :size="13" />安全风险</span>
                <span v-if="ticket.source === 'VOICE'" class="voice-mark">语音提交</span>
                <span v-if="ticket.echoCount > 0" class="echo-mark"><Layers :size="13" />回声 ×{{ ticket.echoCount }}</span>
                <span v-if="ticket.resonanceCount > 0" class="resonance-mark"><Waves :size="13" />共鸣 ×{{ ticket.resonanceCount }}</span>
              </div>
              <p class="row-desc">{{ ticket.description }}</p>
              <div class="row-meta">
                <span><Hash :size="12" />{{ ticket.ticketNo }}</span>
                <span><UserRound :size="13" />{{ ticket.reporterName }}</span>
                <span><Clock3 :size="13" />{{ relativeTime(ticket.createdAt) }}提交</span>
              </div>
            </div>
            <div class="row-side">
              <div class="row-status-stack">
                <StatusBadge :status="ticket.status" />
                <span v-if="slaInfo(ticket, slaNow)" class="sla-chip" :class="`sla-${slaInfo(ticket, slaNow).state.toLowerCase()}`"><Clock3 :size="12" />{{ slaInfo(ticket, slaNow).label }}</span>
              </div>
              <span class="row-assignee" :class="{ assigned: ticket.assigneeName }">{{ assigneeLabel(ticket) }}</span>
              <ChevronRight :size="17" class="row-chevron" />
            </div>
          </router-link>
        </div>

        <footer v-if="!loading && !loadError && total > 0" class="queue-foot">
          <span>第 {{ page }} / {{ totalPages }} 页 · 每页 {{ pageSize }} 条</span>
          <div class="pager">
            <button class="pager-btn" type="button" :disabled="page <= 1" aria-label="上一页" @click="goPage(page - 1)">
              <ChevronLeft :size="16" />
            </button>
            <span class="pager-current">{{ page }}</span>
            <button class="pager-btn" type="button" :disabled="page >= totalPages" aria-label="下一页" @click="goPage(page + 1)">
              <ChevronRight :size="16" />
            </button>
          </div>
        </footer>
      </section>

      <aside class="dispatch-aside">
        <section class="panel team-panel">
          <div class="aside-head">
            <div class="aside-title"><UsersRound :size="18" :stroke-width="1.8" /><h2>值班维修员</h2></div>
            <span class="aside-sub">在办含待验收</span>
          </div>
          <div v-if="!insights" class="team-loading">
            <div v-for="n in 3" :key="n" class="team-skel">
              <div class="skeleton" style="width: 36px; height: 36px; border-radius: 10px;"></div>
              <div class="skel-lines"><div class="skeleton" style="width: 45%; height: 14px;"></div><div class="skeleton" style="width: 68%; height: 11px;"></div></div>
            </div>
          </div>
          <ul v-else class="team-list">
            <li v-for="tech in technicians" :key="tech.userId" class="team-item">
              <div class="team-top">
                <div class="tech-avatar">{{ initials(tech.displayName) }}</div>
                <div class="tech-info">
                  <strong>{{ tech.displayName }}</strong>
                  <span>{{ tech.title }}</span>
                </div>
                <div class="tech-load">
                  <strong>{{ tech.activeCount }}</strong><small>在办</small>
                </div>
              </div>
              <div class="tech-tags">
                <span v-for="skill in (tech.skillTags || '').split(',')" :key="skill" class="soft-chip">{{ skill }}</span>
              </div>
              <div class="tech-meter" aria-hidden="true">
                <span :style="{ width: `${Math.max(8, (tech.activeCount / maxLoad) * 100)}%` }" :class="{ busy: tech.activeCount >= 3 }"></span>
              </div>
              <div class="tech-foot">
                <span v-if="tech.urgentActiveCount > 0" class="tech-urgent">{{ tech.urgentActiveCount }} 单高危／紧急</span>
                <span v-else>暂无高危积压</span>
                <span>平均办结 {{ formatMinutes(tech.avgResolveMinutes) }}</span>
              </div>
            </li>
          </ul>
          <router-link to="/insights" class="insight-link">
            查看运行分析
            <ArrowUpRight :size="15" />
          </router-link>
        </section>

        <section v-if="overview" class="aside-numbers" aria-label="累计概况">
          <div><strong>{{ overview.closed }}</strong><span>累计已闭环</span></div>
          <i></i>
          <div><strong>{{ formatMinutes(overview.avgResponseMinutes) }}</strong><span>平均响应</span></div>
          <i></i>
          <div><strong>{{ overview.avgSatisfaction ? `${overview.avgSatisfaction} / 5` : '—' }}</strong><span>验收满意度</span></div>
        </section>
      </aside>
    </div>
  </div>
</template>

<style scoped>
.dispatch-page {
  max-width: 1440px;
}

.risk-banner {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 46px;
  padding: 8px 14px 8px 10px;
  margin-bottom: 14px;
  background: #fbecdb;
  border: 1px solid #ecd3b0;
  border-radius: 12px;
  color: #794015;
  font-size: 13px;
}

.risk-banner.calm {
  background: var(--green-soft);
  border-color: #cbded4;
  color: var(--green);
}

.risk-icon {
  flex-shrink: 0;
  width: 30px;
  height: 30px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  background: rgba(185, 75, 50, 0.1);
  color: var(--red-deep);
}

.risk-banner.calm .risk-icon {
  background: rgba(30, 89, 73, 0.09);
  color: var(--green);
}

.risk-banner p {
  flex: 1;
  line-height: 1.55;
}

.risk-banner strong {
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.risk-action {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-weight: 650;
  font-size: 12.5px;
  color: #8d3b19;
  padding: 5px 8px;
  border-radius: 7px;
}

.risk-action:hover {
  background: rgba(141, 59, 25, 0.08);
}

.dispatch-metrics {
  margin-bottom: 22px;
}

.summary-error {
  margin-bottom: 18px;
  padding: 11px 14px;
  background: var(--red-soft);
  border: 1px solid #efc9bc;
  border-radius: 10px;
  color: var(--red-deep);
  font-size: 13px;
}

.summary-error .link-inline {
  margin-left: 10px;
  color: var(--red-deep);
  text-decoration: underline;
}

.workbench-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 300px;
  align-items: start;
  gap: 22px;
}

.queue-panel {
  overflow: hidden;
}

.queue-top {
  padding: 22px 22px 0;
}

.queue-heading {
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.queue-heading h2 {
  font-family: var(--font-serif);
  font-size: 22px;
  font-weight: 700;
  line-height: 1.4;
}

.queue-total {
  font-size: 12px;
  color: var(--muted);
}

.status-tabs {
  display: flex;
  gap: 4px;
  margin-top: 14px;
  border-bottom: 1px solid var(--line);
  overflow-x: auto;
  scrollbar-width: none;
}

.status-tabs::-webkit-scrollbar {
  display: none;
}

.status-tab {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 0 11px 11px;
  color: var(--muted);
  font-weight: 600;
  font-size: 13.5px;
  white-space: nowrap;
  transition: color 0.15s;
}

.status-tab:hover {
  color: var(--ink);
}

.status-tab.active {
  color: var(--green-deep);
  font-weight: 700;
}

.status-tab.active::after {
  content: "";
  position: absolute;
  left: 11px;
  right: 11px;
  bottom: -1px;
  height: 3px;
  background: var(--amber);
  border-radius: 3px 3px 0 0;
}

.tab-count {
  display: inline-grid;
  place-items: center;
  min-width: 18px;
  height: 18px;
  padding: 0 4px;
  border-radius: 5px;
  background: #f0e9dc;
  color: #716b5f;
  font-size: 11px;
  font-weight: 650;
  font-variant-numeric: tabular-nums;
}

.status-tab.active .tab-count {
  background: var(--green-soft);
  color: var(--green);
}

.filter-row {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 14px 22px;
  background: var(--surface-soft);
  border-bottom: 1px solid var(--line);
}

.search-box {
  position: relative;
  flex: 1;
  min-width: 180px;
}

.search-box > svg {
  position: absolute;
  left: 11px;
  top: 50%;
  transform: translateY(-50%);
  color: var(--muted-light);
  pointer-events: none;
}

.search-box input {
  width: 100%;
  height: 38px;
  padding: 0 32px 0 36px;
  background: var(--surface);
  border: 1px solid var(--line-strong);
  border-radius: 9px;
  outline: none;
  font-size: 13px;
  color: var(--ink);
  transition: border-color 0.16s, box-shadow 0.16s;
}

.search-box input:focus {
  border-color: var(--green);
  box-shadow: 0 0 0 3px rgba(30, 89, 73, 0.1);
}

.search-box input::placeholder {
  color: #9b9b91;
}

.search-box input::-webkit-search-cancel-button {
  display: none;
}

.clear-search {
  position: absolute;
  right: 6px;
  top: 50%;
  transform: translateY(-50%);
  width: 26px;
  height: 26px;
  display: grid;
  place-items: center;
  border-radius: 6px;
  color: var(--muted);
}

.clear-search:hover {
  background: var(--paper);
}

.compact-select {
  flex: 0 0 138px;
}

.compact-select .select {
  height: 38px;
  font-size: 12.5px;
  padding-left: 10px;
  padding-right: 28px;
  background: var(--surface);
  border-color: var(--line-strong);
}

.compact-select .select-chevron {
  right: 9px;
}

.clear-filter {
  flex-shrink: 0;
  color: var(--muted);
  font-size: 12px;
  padding: 0 6px;
}

.queue-list {
  display: flex;
  flex-direction: column;
}

.queue-row {
  position: relative;
  display: grid;
  grid-template-columns: 62px minmax(0, 1fr) auto;
  gap: 10px;
  align-items: start;
  padding: 17px 20px 16px 18px;
  border-bottom: 1px solid #eee7da;
  border-left: 3px solid transparent;
  transition: background-color 0.16s, border-color 0.16s;
}

.queue-row:hover {
  background: #fcf8ef;
}

.queue-row.row-critical {
  border-left-color: #c2563c;
}

.queue-row.row-high {
  border-left-color: #d98a3c;
}

.queue-row.row-merged {
  border-left-color: #c8b79f;
  background: #fbf8f2;
}

.row-urgency {
  padding-top: 3px;
  padding-left: 3px;
}

.row-title-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 9px;
}

.row-title-line h3 {
  color: var(--ink);
  font-family: var(--font-sans);
  font-size: 16px;
  font-weight: 680;
  line-height: 1.5;
  letter-spacing: -0.005em;
}

.safety-mark,
.voice-mark,
.echo-mark {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: 10.5px;
  font-weight: 650;
  padding: 1px 5px;
  border-radius: 4px;
  line-height: 1.55;
}

.resonance-mark {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: #984c3e;
  background: #fbe5da;
  font-size: 10.5px;
  font-weight: 650;
  padding: 1px 5px;
  border-radius: 4px;
  line-height: 1.55;
}

.safety-mark {
  color: var(--red-deep);
  background: var(--red-soft);
}

.voice-mark {
  color: var(--green);
  background: var(--green-soft);
}

.echo-mark {
  color: #895015;
  background: #f9e8cf;
  border: 1px solid #eed5ac;
}

.echo-ticket-mark {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: #84613b;
  font-size: 11.5px;
  font-weight: 650;
  white-space: nowrap;
}

.row-desc {
  margin-top: 4px;
  color: #5d6963;
  font-size: 13px;
  line-height: 1.7;
  display: -webkit-box;
  -webkit-line-clamp: 1;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.row-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 15px;
  margin-top: 7px;
  color: #8c9088;
  font-size: 11.5px;
  line-height: 1.5;
}

.row-meta span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.row-side {
  display: grid;
  grid-template-columns: auto 17px;
  column-gap: 10px;
  row-gap: 6px;
  align-items: center;
  justify-items: end;
  padding-top: 1px;
}

.row-assignee {
  grid-column: 1 / 2;
  color: var(--muted-light);
  font-size: 11.5px;
  white-space: nowrap;
}

/* v1.6 SLA 时限状态——在队列每一行直接可见，不必进值守台才看到超时 */
.row-status-stack { grid-column: 1 / 2; display: flex; flex-direction: column; align-items: flex-end; gap: 5px; }
.sla-chip { display: inline-flex; align-items: center; gap: 3px; padding: 2px 5px; border-radius: 5px; font-size: 9px; font-weight: 650; line-height: 1.45; white-space: nowrap; }
.sla-chip.sla-overdue { color: #9a372c; background: #f9e0d9; border: 1px solid #f0c5b9; }
.sla-chip.sla-due_soon { color: #8b5f1c; background: #fbefd3; border: 1px solid #ecd8a4; }
.sla-chip.sla-on_track { color: #2a6b58; background: #e2f0e7; border: 1px solid #c5ddcf; }
.sla-chip.sla-paused { color: #787d6e; background: #f1f0e6; border: 1px solid #e4e2d2; }

.row-assignee.assigned {
  color: var(--muted);
}

.row-chevron {
  grid-column: 2 / 3;
  grid-row: 1 / 3;
  color: #b6b0a2;
  transition: transform 0.16s, color 0.16s;
}

.queue-row:hover .row-chevron {
  color: var(--green);
  transform: translateX(2px);
}

.queue-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 20px;
  color: var(--muted);
  font-size: 12px;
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
  transition: background-color 0.15s, border-color 0.15s;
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

.queue-loading {
  padding: 0 22px;
}

.queue-skel {
  display: flex;
  gap: 16px;
  align-items: flex-start;
  padding: 19px 0;
  border-bottom: 1px solid #eee7da;
}

.skel-lines {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.queue-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  padding: 62px 24px 66px;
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
  margin-bottom: 16px;
}

.state-icon.error {
  color: var(--red);
  background: var(--red-soft);
  border-color: #efc9bc;
}

.queue-state h3 {
  font-family: var(--font-serif);
  font-size: 20px;
  font-weight: 700;
}

.queue-state p {
  margin-top: 5px;
  color: var(--muted);
  font-size: 13px;
  line-height: 1.8;
  max-width: 380px;
}

.queue-state .btn {
  margin-top: 16px;
}

.dispatch-aside {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.team-panel {
  padding: 19px 18px 14px;
}

.aside-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 13px;
  border-bottom: 1px solid var(--line);
}

.aside-title {
  display: flex;
  align-items: center;
  gap: 7px;
}

.aside-title svg {
  color: var(--green);
}

.aside-title h2 {
  font-family: var(--font-serif);
  font-size: 18px;
  font-weight: 700;
  line-height: 1.4;
}

.aside-sub {
  font-size: 10.5px;
  color: var(--muted-light);
  white-space: nowrap;
}

.team-list {
  display: flex;
  flex-direction: column;
}

.team-item {
  padding: 14px 0 12px;
  border-bottom: 1px solid #eee7da;
}

.team-top {
  display: flex;
  align-items: center;
  gap: 9px;
}

.tech-avatar {
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  flex-shrink: 0;
  border-radius: 10px;
  color: var(--green-deep);
  background: #efe6d2;
  font-family: var(--font-serif);
  font-weight: 700;
  font-size: 17px;
}

.tech-info {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-width: 0;
  line-height: 1.5;
}

.tech-info strong {
  font-size: 13.5px;
  font-weight: 680;
}

.tech-info span {
  font-size: 11px;
  color: var(--muted-light);
}

.tech-load {
  display: flex;
  align-items: baseline;
  gap: 3px;
  color: var(--muted);
  flex-shrink: 0;
}

.tech-load strong {
  font-size: 21px;
  font-weight: 680;
  color: var(--ink);
  font-variant-numeric: tabular-nums;
}

.tech-load small {
  font-size: 10.5px;
}

.tech-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  margin-top: 10px;
  padding-left: 45px;
}

.tech-tags .soft-chip {
  min-height: 21px;
  font-size: 10.5px;
  background: #f7f2e7;
  border-color: #e9dfcd;
  color: #716a5a;
  padding: 0 6px;
}

.tech-meter {
  margin: 11px 0 6px 45px;
  height: 4px;
  background: #eee7d9;
  border-radius: 4px;
  overflow: hidden;
}

.tech-meter span {
  display: block;
  height: 100%;
  background: #5e917f;
  border-radius: inherit;
  transition: width 0.35s var(--ease);
}

.tech-meter span.busy {
  background: #d08d51;
}

.tech-foot {
  padding-left: 45px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 10.5px;
  color: var(--muted-light);
  line-height: 1.55;
}

.tech-foot .tech-urgent {
  color: var(--red-deep);
  font-weight: 600;
}

.insight-link {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  width: 100%;
  padding-top: 13px;
  color: var(--green);
  font-size: 12.5px;
  font-weight: 650;
}

.insight-link:hover {
  color: var(--green-dark);
  text-decoration: underline;
  text-underline-offset: 3px;
}

.team-loading {
  padding-top: 4px;
}

.team-skel {
  display: flex;
  gap: 10px;
  padding: 13px 0;
  border-bottom: 1px solid #eee7da;
}

.aside-numbers {
  display: flex;
  align-items: stretch;
  justify-content: space-between;
  gap: 4px;
  padding: 15px 15px 14px;
  background: var(--green-deep);
  color: #f8f1df;
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
}

.aside-numbers > div {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
  flex: 1;
  text-align: center;
}

.aside-numbers strong {
  font-size: 14px;
  font-weight: 680;
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}

.aside-numbers span {
  font-size: 10px;
  color: #a9c0b4;
  white-space: nowrap;
}

.aside-numbers i {
  width: 1px;
  background: rgba(247, 237, 215, 0.14);
  flex-shrink: 0;
}

@media (max-width: 1200px) {
  .workbench-grid {
    grid-template-columns: minmax(0, 1fr) 276px;
    gap: 16px;
  }
  .compact-select {
    flex-basis: 126px;
  }
}

@media (max-width: 1020px) {
  .workbench-grid {
    grid-template-columns: 1fr;
  }
  .dispatch-aside {
    display: grid;
    grid-template-columns: minmax(0, 1fr) 250px;
    align-items: start;
    gap: 14px;
  }
}

@media (max-width: 760px) {
  .dispatch-page .page-head {
    flex-direction: row;
    align-items: flex-end;
  }
  .dispatch-page .page-sub {
    display: none;
  }
  .dispatch-metrics {
    margin-bottom: 14px;
  }
  .risk-banner {
    align-items: flex-start;
    flex-wrap: wrap;
  }
  .risk-action {
    margin-left: 40px;
  }
  .queue-top {
    padding: 18px 15px 0;
  }
  .filter-row {
    flex-wrap: wrap;
    padding: 12px 15px;
  }
  .search-box {
    flex-basis: 100%;
  }
  .compact-select {
    flex: 1 1 130px;
  }
  .queue-row {
    grid-template-columns: 56px minmax(0, 1fr);
    padding: 15px 14px 14px 12px;
  }
  .row-side {
    grid-column: 2 / 3;
    display: flex;
    justify-content: flex-start;
    align-items: center;
    gap: 8px;
    margin-top: 6px;
  }
  .row-chevron {
    display: none;
  }
  .row-desc {
    -webkit-line-clamp: 2;
  }
  .dispatch-aside {
    display: flex;
  }
  .workbench-grid {
    display: flex;
    flex-direction: column;
    gap: 16px;
  }
  .queue-panel {
    width: 100%;
  }
  .queue-foot {
    padding: 11px 14px;
  }
}
</style>
