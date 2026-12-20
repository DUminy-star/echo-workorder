<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import {
  RotateCw,
  BadgeInfo,
  CircleAlert,
  TrendingUp,
  UsersRound,
  ArrowUpRight,
  Clock3,
  FileText,
  Layers,
  Copy,
  Check,
  X,
  LoaderCircle,
  Telescope,
} from 'lucide-vue-next'
import { statsApi } from '../api'
import EchoAtlas from '../components/EchoAtlas.vue'
import { useToastStore } from '../stores/toast'
import { categoryIcon } from '../utils/ui'
import {
  formatMinutes,
  formatClock,
  formatDateTime,
  initials,
} from '../utils/format'

const toast = useToastStore()
const route = useRoute()
const data = ref(null)
const atlas = ref(null)
const loading = ref(true)
const refreshing = ref(false)
const error = ref('')
const updatedAt = ref(null)
const showBrief = ref(false)
const briefData = ref(null)
const briefLoading = ref(false)
const briefError = ref('')
const copied = ref(false)
let copiedTimer = null

const overview = computed(() => data.value?.overview || null)
const categories = computed(() => data.value?.categories || [])
const technicians = computed(() => data.value?.technicians || [])
const trend = computed(() => data.value?.trend || [])
const maxCategory = computed(() => Math.max(1, ...categories.value.map((c) => Number(c.count || 0))))
const maxActive = computed(() => Math.max(1, ...technicians.value.map((t) => Number(t.activeCount || 0))))

const chart = computed(() => {
  const points = trend.value
  if (!points.length) return null
  const width = 700
  const height = 268
  const left = 40
  const right = 14
  const top = 24
  const bottom = 38
  const innerW = width - left - right
  const innerH = height - top - bottom
  const rawMax = Math.max(1, ...points.map((p) => Math.max(Number(p.created), Number(p.closed))))
  const niceMax = rawMax <= 4 ? 4 : rawMax <= 8 ? 8 : Math.ceil(rawMax / 4) * 4
  const groupW = innerW / points.length
  const barW = 18
  const gap = 5
  const yFor = (value) => top + innerH - (Number(value) / niceMax) * innerH
  const bars = points.map((p, i) => {
    const center = left + groupW * i + groupW / 2
    const createdH = (Number(p.created) / niceMax) * innerH
    const closedH = (Number(p.closed) / niceMax) * innerH
    return {
      ...p,
      label: i === points.length - 1 ? '今天' : p.label,
      center,
      createdX: center - gap / 2 - barW,
      closedX: center + gap / 2,
      createdY: top + innerH - createdH,
      closedY: top + innerH - closedH,
      createdH,
      closedH,
      barW,
    }
  })
  const ticks = [0, 1, 2, 3, 4].map((i) => {
    const value = Math.round((niceMax * i) / 4)
    return { value, y: yFor(value) }
  })
  return { width, height, left, right, top, bottom, innerW, innerH, niceMax, bars, ticks }
})

const trendTotals = computed(() => {
  const created = trend.value.reduce((sum, p) => sum + Number(p.created || 0), 0)
  const closed = trend.value.reduce((sum, p) => sum + Number(p.closed || 0), 0)
  return { created, closed }
})

const topCategory = computed(() => {
  if (!categories.value.length) return null
  return [...categories.value].sort((a, b) => Number(b.count) - Number(a.count))[0]
})

const brief = computed(() => {
  const o = overview.value
  if (!o) return ''
  const parts = []
  if (o.unassignedRisk > 0) {
    parts.push(`当前有 ${o.unassignedRisk} 单高危或紧急工单等待派单，建议优先处置。`)
  } else if (o.highRiskOpen > 0) {
    parts.push(`当前有 ${o.highRiskOpen} 单高危或紧急工单未闭环，均已有负责人跟进。`)
  } else {
    parts.push('当前没有未闭环的高危或紧急工单。')
  }
  parts.push(`今日新增 ${o.newToday} 单，今日已闭环 ${o.closedToday} 单。`)
  if (o.merged > 0) parts.push(`已聚合 ${o.merged} 条重复回声。`)
  if (o.resonances > 0) parts.push(`还有 ${o.resonances} 声共鸣汇入既有主工单。`)
  if (technicians.value.length) {
    const max = Math.max(...technicians.value.map((t) => Number(t.activeCount || 0)))
    if (max > 0) {
      const names = technicians.value.filter((t) => Number(t.activeCount) === max).map((t) => t.displayName).join('、')
      parts.push(`当前在办量最高的是 ${names}，${max} 单。`)
    }
  }
  return parts.join('')
})

async function load(showToast = false) {
  if (!showToast) loading.value = true
  error.value = ''
  try {
    const [insightsData, atlasData] = await Promise.all([statsApi.insights(), statsApi.atlas()])
    data.value = insightsData
    atlas.value = atlasData
    updatedAt.value = new Date()
    if (showToast) toast.success('运行数据已更新')
  } catch (e) {
    error.value = e.message || '运行数据加载失败'
  } finally {
    loading.value = false
    refreshing.value = false
  }
}

async function refresh() {
  if (refreshing.value) return
  refreshing.value = true
  await load(true)
}

async function openHandover() {
  showBrief.value = true
  briefLoading.value = true
  briefError.value = ''
  copied.value = false
  try {
    briefData.value = await statsApi.handover()
  } catch (e) {
    briefError.value = e.message || '交接简报生成失败'
  } finally {
    briefLoading.value = false
  }
}

function closeHandover() {
  showBrief.value = false
}

async function copyMarkdown() {
  const text = briefData.value?.markdown
  if (!text) return
  let ok = false
  try {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      await navigator.clipboard.writeText(text)
      ok = true
    }
  } catch {
    ok = false
  }
  if (!ok) {
    try {
      const area = document.createElement('textarea')
      area.value = text
      area.style.position = 'fixed'
      area.style.opacity = '0'
      document.body.appendChild(area)
      area.select()
      ok = document.execCommand('copy')
      document.body.removeChild(area)
    } catch {
      ok = false
    }
  }
  if (ok) {
    copied.value = true
    toast.success('交接简报已复制到剪贴板')
    window.clearTimeout(copiedTimer)
    copiedTimer = window.setTimeout(() => { copied.value = false }, 2600)
  } else {
    toast.error('浏览器未允许自动复制，请手动选择简报内容复制')
  }
}

watch(showBrief, (value) => {
  document.body.style.overflow = value ? 'hidden' : ''
})

onBeforeUnmount(() => {
  document.body.style.overflow = ''
  window.clearTimeout(copiedTimer)
})

function loadText(tech) {
  if (tech.activeCount === 0) return '空闲'
  if (tech.activeCount >= 3) return '较忙'
  return '在处理'
}

function resolveHoursText(minutes) {
  if (minutes === null || minutes === undefined || Number.isNaN(Number(minutes))) return '—'
  return (Number(minutes) / 60).toFixed(1)
}

onMounted(async () => {
  await load()
  if (route.query.brief === '1' && !error.value) await openHandover()
})
</script>

<template>
  <div class="page-wrap insights-page">
    <header class="page-head">
      <div>
        <h1 class="page-title">运行分析</h1>
        <p class="page-sub">从真实工单里看当前的服务节奏。这里的数字全部由工单表实时汇总，没有写死的统计。</p>
      </div>
      <div class="page-actions">
        <span v-if="updatedAt" class="updated-time">更新于 {{ formatClock(updatedAt) }}</span>
        <router-link to="/atlas" class="btn btn-secondary"><Telescope :size="16" />打开回声星图</router-link>
        <button class="btn btn-accent" type="button" :disabled="loading" @click="openHandover">
          <FileText :size="16" />值班交接简报
        </button>
        <button class="btn btn-secondary" type="button" :disabled="refreshing || loading" @click="refresh">
          <RotateCw :size="16" :class="{ spin: refreshing }" />{{ refreshing ? '更新中' : '刷新数据' }}
        </button>
      </div>
    </header>

    <div v-if="loading" class="ins-loading">
      <div class="metric-rail"><div v-for="n in 4" :key="n" class="metric-cell"><div class="skeleton" style="width: 40%; height: 12px;"></div><div class="skeleton" style="width: 52%; height: 34px; margin-top: 10px;"></div><div class="skeleton" style="width: 70%; height: 11px; margin-top: 7px;"></div></div></div>
      <div class="ins-grid">
        <div class="panel ins-block"><div class="skeleton" style="width: 35%; height: 20px;"></div><div class="skeleton" style="width: 100%; height: 245px; margin-top: 22px;"></div></div>
        <div class="panel ins-block"><div class="skeleton" style="width: 45%; height: 20px;"></div><div v-for="n in 5" :key="n" class="skeleton" style="width: 100%; height: 30px; margin-top: 16px;"></div></div>
      </div>
    </div>

    <div v-else-if="error || !data" class="panel ins-error">
      <div class="error-mark"><CircleAlert :size="31" :stroke-width="1.6" /></div>
      <h2>运行分析暂时加载失败</h2>
      <p>{{ error || '没有取得统计数据，请稍后再试。' }}</p>
      <button class="btn btn-secondary" type="button" @click="load()">重新加载</button>
    </div>

    <template v-else>
      <div class="metric-rail insights-metrics">
        <div class="metric-cell">
          <div class="metric-label">累计受理</div>
          <div class="metric-value">{{ overview.total }}<small>单</small></div>
          <div class="metric-note">今日新增 {{ overview.newToday }} 单 · 并单 {{ overview.merged }} · 共鸣 {{ overview.resonances }} 声</div>
        </div>
        <div class="metric-cell">
          <div class="metric-label">平均派单响应</div>
          <div class="metric-value accent-green">{{ overview.avgResponseMinutes ?? '—' }}<small v-if="overview.avgResponseMinutes !== null">分钟</small></div>
          <div class="metric-note">从提交到分配负责人</div>
        </div>
        <div class="metric-cell">
          <div class="metric-label">平均维修用时</div>
          <div class="metric-value">{{ resolveHoursText(overview.avgResolveMinutes) }}<small v-if="overview.avgResolveMinutes !== null">小时</small></div>
          <div class="metric-note">从提交到维修完成（{{ formatMinutes(overview.avgResolveMinutes) }}）</div>
        </div>
        <div class="metric-cell">
          <div class="metric-label">报修人满意度</div>
          <div class="metric-value accent-amber">{{ overview.avgSatisfaction ?? '—' }}<small v-if="overview.avgSatisfaction !== null">/ 5 星</small></div>
          <div class="metric-note">来自 {{ overview.closed }} 张已闭环工单</div>
        </div>
      </div>

      <div class="brief-strip">
        <div class="brief-icon"><BadgeInfo :size="19" :stroke-width="1.9" /></div>
        <p><strong>值班观察</strong>{{ brief }}</p>
      </div>

      <EchoAtlas v-if="atlas" :atlas="atlas" />

      <div class="ins-grid">
        <section class="panel ins-block trend-block">
          <div class="block-head">
            <div>
              <h2>近 7 天工单趋势</h2>
              <p>每天新增与完成闭环的数量</p>
            </div>
            <div class="chart-legend">
              <span><i class="dot created"></i>新增工单</span>
              <span><i class="dot closed"></i>闭环工单</span>
            </div>
          </div>
          <div v-if="chart" class="chart-wrap">
            <svg :viewBox="`0 0 ${chart.width} ${chart.height}`" role="img" aria-label="近七天每日新增和闭环工单柱状图" preserveAspectRatio="xMidYMid meet">
              <g class="grid-lines">
                <template v-for="tick in chart.ticks" :key="tick.value">
                  <line :x1="chart.left" :x2="chart.width - chart.right" :y1="tick.y" :y2="tick.y" />
                  <text :x="chart.left - 11" :y="tick.y + 4" text-anchor="end">{{ tick.value }}</text>
                </template>
              </g>
              <g v-for="bar in chart.bars" :key="bar.date">
                <rect
                  v-if="bar.created > 0"
                  :x="bar.createdX" :y="bar.createdY" :width="bar.barW" :height="bar.createdH" rx="3"
                  fill="#2f7966"
                ><title>{{ bar.date }} 新增 {{ bar.created }} 单</title></rect>
                <rect
                  v-if="bar.closed > 0"
                  :x="bar.closedX" :y="bar.closedY" :width="bar.barW" :height="bar.closedH" rx="3"
                  fill="#e2a454"
                ><title>{{ bar.date }} 闭环 {{ bar.closed }} 单</title></rect>
                <text v-if="bar.created > 0" class="bar-value created-value" :x="bar.createdX + bar.barW / 2" :y="bar.createdY - 6" text-anchor="middle">{{ bar.created }}</text>
                <text v-if="bar.closed > 0" class="bar-value closed-value" :x="bar.closedX + bar.barW / 2" :y="bar.closedY - 6" text-anchor="middle">{{ bar.closed }}</text>
                <text class="axis-label" :x="bar.center" :y="chart.height - 13" text-anchor="middle">{{ bar.label }}</text>
              </g>
            </svg>
          </div>
          <p class="block-foot">近 7 天共新增 {{ trendTotals.created }} 单，完成闭环 {{ trendTotals.closed }} 单。今日数据统计到 {{ formatClock(updatedAt) }}。</p>
        </section>

        <section class="panel ins-block category-block">
          <div class="block-head">
            <div>
              <h2>故障类型分布</h2>
              <p>哪类问题最常出现</p>
            </div>
            <span v-if="topCategory" class="top-tag">最多：{{ topCategory.categoryName }}</span>
          </div>
          <ul class="category-list">
            <li v-for="cat in categories" :key="cat.categoryId">
              <div class="cat-head">
                <span class="cat-name">
                  <span class="cat-icon"><component :is="categoryIcon(cat.categoryCode)" :size="16" :stroke-width="1.75" /></span>
                  {{ cat.categoryName }}
                </span>
                <span class="cat-numbers"><strong>{{ cat.count }}</strong> 单<span v-if="cat.openCount > 0" class="cat-open">在办 {{ cat.openCount }}</span></span>
              </div>
              <div class="cat-track"><span :style="{ width: `${Math.max(cat.count > 0 ? 3 : 0, (cat.count / maxCategory) * 100)}%` }"></span></div>
            </li>
          </ul>
          <p class="block-foot">按累计工单数统计；“在办”包含待派单、处理中和待验收。</p>
        </section>
      </div>

      <section class="panel ins-block team-block">
        <div class="block-head">
          <div>
            <h2>维修团队负载</h2>
            <p>当前在办任务与服务完成情况</p>
          </div>
          <router-link to="/dispatch" class="link-inline team-link">回到工单调度 <ArrowUpRight :size="15" /></router-link>
        </div>
        <div class="team-table-wrap">
          <table class="team-table">
            <thead>
              <tr><th>维修人员</th><th>技能标签</th><th>当前在办</th><th>高危／紧急在办</th><th>已提交完成</th><th>平均完成用时</th><th>当前负荷</th></tr>
            </thead>
            <tbody>
              <tr v-for="tech in technicians" :key="tech.userId">
                <td>
                  <div class="member-cell">
                    <div class="member-avatar">{{ initials(tech.displayName) }}</div>
                    <div><strong>{{ tech.displayName }}</strong><span>{{ tech.title }}</span></div>
                  </div>
                </td>
                <td><div class="skill-cell"><span v-for="skill in (tech.skillTags || '').split(',')" :key="skill">{{ skill }}</span></div></td>
                <td><span class="big-number">{{ tech.activeCount }}</span><small class="unit">单</small></td>
                <td><span class="urgent-number" :class="{ zero: tech.urgentActiveCount === 0 }">{{ tech.urgentActiveCount }}</span><small class="unit">单</small></td>
                <td><span class="plain-number">{{ tech.resolvedTotal }}</span><small class="unit">单</small></td>
                <td class="avg-time">{{ formatMinutes(tech.avgResolveMinutes) }}</td>
                <td>
                  <div class="load-cell">
                    <div class="load-track"><span :style="{ width: `${Math.max(6, (tech.activeCount / maxActive) * 100)}%` }" :class="{ high: tech.activeCount >= 3 }"></span></div>
                    <span class="load-text">{{ loadText(tech) }}</span>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <p class="block-foot">当前在办 = 处理中 + 待验收；已提交完成包含待验收和已闭环；平均完成用时按“提交报修 → 提交完成”计算。</p>
      </section>
    </template>

    <Teleport to="body">
      <Transition name="sheet-fade">
        <div v-if="showBrief" class="handover-overlay" @click.self="closeHandover">
          <section class="handover-sheet" role="dialog" aria-modal="true" aria-labelledby="handover-title">
            <header class="handover-head">
              <div>
                <p class="sheet-kicker"><FileText :size="15" />值班交接 · 真实数据汇总</p>
                <h2 id="handover-title">{{ briefData?.title || '正在整理交接简报' }}</h2>
                <p v-if="briefData" class="sheet-time">生成时间 {{ briefData.generatedAt }} · 仅调度员可见</p>
              </div>
              <button type="button" class="icon-btn sheet-close" aria-label="关闭交接简报" @click="closeHandover"><X :size="20" /></button>
            </header>
            <div v-if="briefLoading" class="handover-loading">
              <LoaderCircle :size="32" :stroke-width="1.6" class="spin" />
              <p>正在汇总实时统计、重点工单、回声热点与团队负载…</p>
            </div>
            <div v-else-if="briefError" class="handover-error">
              <CircleAlert :size="27" :stroke-width="1.6" />
              <p>{{ briefError }}</p>
              <button type="button" class="btn btn-secondary btn-sm" @click="openHandover">重新生成</button>
            </div>
            <template v-else-if="briefData">
              <div class="handover-scroll">
                <div class="handover-headline">
                  <div class="headline-icon"><Layers :size="20" :stroke-width="1.8" /></div>
                  <p>{{ briefData.headline }}</p>
                </div>
                <section v-for="section in briefData.sections" :key="section.heading" class="handover-section">
                  <h3>{{ section.heading }}</h3>
                  <ul>
                    <li v-for="item in section.items" :key="item"><span class="handover-bullet"></span><span>{{ item }}</span></li>
                  </ul>
                </section>
                <p class="handover-source"><BadgeInfo :size="14" />本简报由数据库中的实时业务数据按透明规则汇总，可复算、可追溯，不含虚构内容。</p>
              </div>
              <footer class="handover-foot">
                <span>可复制为 Markdown，贴到值班群或交接文档。</span>
                <div class="handover-actions">
                  <button type="button" class="btn btn-secondary" @click="copyMarkdown">
                    <Check v-if="copied" :size="16" /><Copy v-else :size="16" />{{ copied ? '已复制' : '复制 Markdown' }}
                  </button>
                  <button type="button" class="btn btn-primary" @click="closeHandover">完成</button>
                </div>
              </footer>
            </template>
          </section>
        </div>
      </Transition>
    </Teleport>
  </div>
</template>

<style scoped>
.insights-page {
  max-width: 1340px;
}

.updated-time {
  color: var(--muted-light);
  font-size: 11.5px;
  margin-right: 3px;
}

.insights-metrics {
  margin-bottom: 14px;
}

.insights-metrics .metric-value {
  font-size: 30px;
}

.brief-strip {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  padding: 11px 14px 11px 11px;
  margin-bottom: 20px;
  border-radius: 11px;
  background: #edf3ec;
  border: 1px solid #d3e1d2;
  color: #3d574c;
}

.brief-icon {
  width: 28px;
  height: 28px;
  display: grid;
  place-items: center;
  flex-shrink: 0;
  color: var(--green);
}

.brief-strip p {
  font-size: 12.5px;
  line-height: 1.75;
}

.brief-strip strong {
  font-weight: 700;
  color: var(--green-deep);
  margin-right: 7px;
}

.ins-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.45fr) minmax(320px, 0.85fr);
  gap: 20px;
  align-items: stretch;
  margin-bottom: 20px;
}

.ins-block {
  padding: 22px 23px 18px;
  min-width: 0;
}

.block-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
}

.block-head h2 {
  font-family: var(--font-serif);
  font-size: 21px;
  font-weight: 700;
  line-height: 1.4;
  color: var(--ink);
}

.block-head p {
  margin-top: 3px;
  color: var(--muted);
  font-size: 12px;
}

.chart-legend {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 12px;
  padding-top: 5px;
  color: var(--muted);
  font-size: 11.5px;
}

.chart-legend span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 2px;
}

.dot.created { background: #2f7966; }
.dot.closed { background: #e2a454; }

.chart-wrap {
  margin: 12px -3px 0;
}

.chart-wrap svg {
  width: 100%;
  height: auto;
  overflow: visible;
}

.grid-lines line {
  stroke: #e9e1d2;
  stroke-width: 1;
  stroke-dasharray: 3 5;
}

.grid-lines text,
.axis-label {
  fill: #8c9289;
  font-size: 11px;
  font-family: var(--font-sans);
}

.bar-value {
  fill: #56665f;
  font-size: 11px;
  font-weight: 650;
  font-family: var(--font-sans);
}

.created-value { fill: #235e50; }
.closed-value { fill: #9a5d18; }

.block-foot {
  margin-top: 12px;
  padding-top: 11px;
  border-top: 1px solid #eee6d8;
  color: var(--muted-light);
  font-size: 11px;
  line-height: 1.7;
}

.top-tag {
  flex-shrink: 0;
  padding: 4px 8px;
  border-radius: 6px;
  background: #f8edda;
  color: #80551e;
  font-size: 10.5px;
  font-weight: 650;
  white-space: nowrap;
}

.category-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
  margin-top: 20px;
}

.cat-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.cat-name {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: var(--ink-soft);
  font-size: 12.5px;
  font-weight: 600;
}

.cat-icon {
  width: 27px;
  height: 27px;
  display: grid;
  place-items: center;
  border-radius: 7px;
  background: #f3ecdf;
  color: #6f684f;
}

.cat-numbers {
  color: var(--muted-light);
  font-size: 11px;
  white-space: nowrap;
}

.cat-numbers strong {
  color: var(--ink);
  font-size: 14px;
  font-weight: 680;
  font-variant-numeric: tabular-nums;
  margin-right: 1px;
}

.cat-open {
  margin-left: 7px;
  color: #986122;
  font-weight: 600;
}

.cat-track {
  height: 6px;
  border-radius: 6px;
  background: #eee7da;
  margin-top: 6px;
  overflow: hidden;
  margin-left: 35px;
}

.cat-track span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: #5d8f7f;
  transition: width 0.45s var(--ease);
}

.team-block {
  padding-bottom: 20px;
}

.team-link {
  font-size: 12px;
  padding-top: 4px;
  white-space: nowrap;
}

.team-table-wrap {
  margin-top: 17px;
  overflow-x: auto;
}

.team-table {
  width: 100%;
  border-collapse: collapse;
  min-width: 850px;
}

.team-table th {
  text-align: left;
  padding: 0 13px 11px;
  color: var(--muted-light);
  font-size: 11px;
  font-weight: 600;
  white-space: nowrap;
  border-bottom: 1px solid var(--line);
}

.team-table th:first-child,
.team-table td:first-child {
  padding-left: 2px;
}

.team-table td {
  padding: 15px 13px;
  border-bottom: 1px solid #eee7da;
  vertical-align: middle;
}

.team-table tbody tr:last-child td {
  border-bottom: none;
  padding-bottom: 7px;
}

.member-cell {
  display: flex;
  align-items: center;
  gap: 9px;
}

.member-avatar {
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  flex-shrink: 0;
  border-radius: 10px;
  background: #efe4ce;
  color: var(--green-deep);
  font-family: var(--font-serif);
  font-weight: 700;
  font-size: 17px;
}

.member-cell > div:last-child {
  display: flex;
  flex-direction: column;
  line-height: 1.5;
}

.member-cell strong {
  font-size: 13.5px;
  font-weight: 680;
  color: var(--ink);
  white-space: nowrap;
}

.member-cell span {
  font-size: 11px;
  color: var(--muted-light);
  white-space: nowrap;
}

.skill-cell {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  max-width: 195px;
}

.skill-cell span {
  font-size: 10.5px;
  color: #6f695a;
  background: #f4efe5;
  border: 1px solid #e8dfcc;
  border-radius: 5px;
  padding: 1px 6px;
  white-space: nowrap;
}

.big-number,
.urgent-number,
.plain-number {
  font-size: 21px;
  font-weight: 680;
  color: var(--ink);
  font-variant-numeric: tabular-nums;
  line-height: 1;
}

.urgent-number {
  color: var(--red-deep);
}

.urgent-number.zero {
  color: var(--muted-light);
  font-weight: 500;
}

.plain-number {
  font-size: 16px;
  font-weight: 650;
  color: var(--ink-soft);
}

.unit {
  font-size: 10.5px;
  color: var(--muted-light);
  margin-left: 2px;
}

.avg-time {
  color: var(--ink-soft);
  font-size: 12.5px;
  font-weight: 600;
  white-space: nowrap;
}

.load-cell {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 130px;
}

.load-track {
  flex: 1;
  height: 5px;
  border-radius: 5px;
  background: #eae3d6;
  overflow: hidden;
}

.load-track span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: #6a9a8a;
}

.load-track span.high {
  background: #d79555;
}

.load-text {
  flex-shrink: 0;
  color: var(--muted);
  font-size: 11px;
  white-space: nowrap;
}

.ins-error {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  padding: 62px 24px 66px;
}

.ins-error .error-mark {
  width: 64px;
  height: 64px;
  display: grid;
  place-items: center;
  border-radius: 18px;
  background: var(--red-soft);
  border: 1px solid #efc9bc;
  color: var(--red);
  margin-bottom: 15px;
}

.ins-error h2 {
  font-family: var(--font-serif);
  font-size: 23px;
  font-weight: 700;
}

.ins-error p {
  margin-top: 6px;
  color: var(--muted);
  font-size: 13px;
}

.ins-error .btn {
  margin-top: 18px;
}

.ins-grid .ins-block {
  min-height: 400px;
}

/* ==================== v1.1 值班交接简报弹窗 ==================== */
.handover-overlay {
  position: fixed;
  inset: 0;
  z-index: 130;
  display: grid;
  place-items: center;
  padding: 24px;
  background: rgba(13, 34, 29, 0.56);
  backdrop-filter: blur(3px);
}

.handover-sheet {
  width: min(800px, 100%);
  max-height: calc(100vh - 48px);
  display: flex;
  flex-direction: column;
  background: #fffdf8;
  border: 1px solid #ded2bd;
  border-radius: 22px;
  box-shadow: 0 30px 90px rgba(6, 25, 20, 0.34);
  overflow: hidden;
}

.handover-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 18px;
  padding: 20px 28px 15px;
  background: #f8f2e6;
  border-bottom: 1px solid #e8dcc8;
}

.sheet-kicker {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--amber-deep);
  font-size: 11.5px;
  font-weight: 700;
  letter-spacing: 0.05em;
  margin-bottom: 5px;
}

.handover-head h2 {
  font-family: var(--font-serif);
  font-size: 27.5px;
  line-height: 1.35;
  font-weight: 700;
  color: var(--green-deep);
  letter-spacing: -0.015em;
}

.sheet-time {
  margin-top: 3px;
  color: var(--muted);
  font-size: 11.5px;
}

.sheet-close {
  flex-shrink: 0;
  color: #6d6a5e;
  background: rgba(255, 253, 248, 0.65);
  border: 1px solid #e2d6c3;
}

.handover-scroll {
  overflow-y: auto;
  padding: 14px 28px 2px;
}

.handover-headline {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 13px;
  border-radius: 11px;
  background: var(--green-soft);
  border: 1px solid #cee0d6;
  color: #285044;
}

.headline-icon {
  flex-shrink: 0;
  width: 30px;
  height: 30px;
  display: grid;
  place-items: center;
  border-radius: 9px;
  background: #fffdf8;
  color: var(--green);
  border: 1px solid #d4e3da;
}

.handover-headline p {
  font-size: 13px;
  line-height: 1.65;
  font-weight: 600;
}

.handover-section {
  padding: 12px 0 1px;
}

.handover-section + .handover-section {
  border-top: 1px dashed #e7dcc9;
  margin-top: 8px;
}

.handover-section h3 {
  display: flex;
  align-items: center;
  gap: 7px;
  font-family: var(--font-serif);
  font-size: 16px;
  line-height: 1.45;
  font-weight: 700;
  color: var(--ink);
  margin-bottom: 4px;
}

.handover-section h3::before {
  content: "";
  width: 4px;
  height: 15px;
  border-radius: 3px;
  background: var(--amber);
}

.handover-section ul {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.handover-section li {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  color: #465850;
  font-size: 12.6px;
  line-height: 1.68;
}

.handover-bullet {
  flex-shrink: 0;
  width: 5px;
  height: 5px;
  margin-top: 8px;
  border-radius: 50%;
  background: #94a69b;
}

.handover-section:first-of-type .handover-bullet {
  background: #c5722c;
}

.handover-source {
  display: flex;
  align-items: flex-start;
  gap: 5px;
  margin-top: 10px;
  padding-top: 8px;
  border-top: 1px solid #eee5d5;
  color: var(--muted-light);
  font-size: 10.3px;
  line-height: 1.65;
}

.handover-source svg {
  flex-shrink: 0;
  margin-top: 2px;
}

.handover-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding: 11px 28px 14px;
  background: #faf6ed;
  border-top: 1px solid #e9decb;
}

.handover-foot > span {
  color: var(--muted);
  font-size: 11.5px;
}

.handover-actions {
  display: flex;
  gap: 8px;
}

.handover-actions .btn {
  min-height: 36px;
  padding: 0 15px;
  font-size: 12.5px;
}

.handover-loading,
.handover-error {
  min-height: 260px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 35px;
  color: var(--muted);
  text-align: center;
}

.handover-loading svg {
  color: var(--amber-deep);
}

.handover-loading p,
.handover-error p {
  font-size: 13px;
  line-height: 1.8;
  max-width: 400px;
}

.handover-error {
  color: var(--red-deep);
}

.sheet-fade-enter-active,
.sheet-fade-leave-active {
  transition: opacity 0.2s var(--ease);
}

.sheet-fade-enter-active .handover-sheet,
.sheet-fade-leave-active .handover-sheet {
  transition: transform 0.24s var(--ease), opacity 0.2s;
}

.sheet-fade-enter-from,
.sheet-fade-leave-to {
  opacity: 0;
}

.sheet-fade-enter-from .handover-sheet,
.sheet-fade-leave-to .handover-sheet {
  transform: translateY(12px);
  opacity: 0;
}

@media (max-width: 1140px) {
  .ins-grid {
    grid-template-columns: 1fr;
  }
  .ins-grid .ins-block {
    min-height: 0;
  }
  .category-list {
    gap: 11px;
  }
}

@media (max-width: 760px) {
  .insights-page .page-actions {
    align-self: flex-start;
  }
  .updated-time {
    display: none;
  }
  .ins-block {
    padding: 18px 16px 16px;
  }
  .block-head {
    flex-direction: column;
    gap: 8px;
  }
  .team-link {
    padding-top: 0;
  }
  .chart-legend {
    padding-top: 0;
  }
  .brief-strip p {
    font-size: 12px;
  }
  .insights-metrics .metric-value {
    font-size: 26px;
  }
  .handover-overlay {
    padding: 10px;
  }
  .handover-sheet {
    max-height: calc(100vh - 20px);
    border-radius: 16px;
  }
  .handover-head {
    padding: 18px 17px 14px;
  }
  .handover-head h2 {
    font-size: 23px;
  }
  .handover-scroll {
    padding: 14px 16px 4px;
  }
  .handover-foot {
    padding: 12px 16px 15px;
  }
  .handover-actions {
    width: 100%;
  }
  .handover-actions .btn {
    flex: 1;
  }
}
</style>
