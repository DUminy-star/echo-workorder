<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import {
  ArrowRight,
  AudioLines,
  AudioWaveform,
  CheckCircle2,
  CircleAlert,
  Clock3,
  FileAudio,
  LoaderCircle,
  MapPin,
  RadioTower,
  RotateCw,
  Search,
  SearchX,
  Send,
  Sparkles,
  Upload,
  Waves,
  X,
} from 'lucide-vue-next'
import StatusBadge from '../components/StatusBadge.vue'
import UrgencyLabel from '../components/UrgencyLabel.vue'
import { aiApi, echoBoardApi, ticketApi } from '../api'
import { useAuthStore } from '../stores/auth'
import { useToastStore } from '../stores/toast'
import { categoryIcon } from '../utils/ui'
import { formatDateTime, formatDurationMs, relativeTime } from '../utils/format'

const auth = useAuthStore()
const toast = useToastStore()
const board = ref(null)
const loading = ref(true)
const refreshing = ref(false)
const error = ref('')
const keyword = ref('')
const categoryFilter = ref('')
const statusFilter = ref('')
const sortBy = ref('resonance')

const activeTicket = ref(null)
const note = ref('')
const submitError = ref('')
const submitting = ref(false)
const voiceInput = ref(null)
const voiceUploading = ref(false)
const voiceError = ref('')
const selectedVoice = ref(null)
const success = ref(null)

const categoryOptions = computed(() => {
  const map = new Map()
  for (const t of board.value?.tickets || []) {
    if (t.categoryCode && !map.has(t.categoryCode)) map.set(t.categoryCode, { code: t.categoryCode, name: t.categoryName })
  }
  return Array.from(map.values())
})

const filtered = computed(() => {
  const q = keyword.value.trim().toLowerCase()
  let list = (board.value?.tickets || []).filter((t) => {
    if (categoryFilter.value && t.categoryCode !== categoryFilter.value) return false
    if (statusFilter.value && t.status !== statusFilter.value) return false
    if (q && !`${t.title} ${t.description} ${t.locationName} ${t.ticketNo} ${t.categoryName}`.toLowerCase().includes(q)) return false
    return true
  })
  const urgencyRank = { CRITICAL: 4, HIGH: 3, NORMAL: 2, LOW: 1 }
  list = [...list]
  if (sortBy.value === 'resonance') list.sort((a, b) => b.resonanceCount - a.resonanceCount || b.echoCount - a.echoCount || urgencyRank[b.urgency] - urgencyRank[a.urgency])
  if (sortBy.value === 'urgency') list.sort((a, b) => urgencyRank[b.urgency] - urgencyRank[a.urgency] || b.resonanceCount - a.resonanceCount)
  return list
})

const hasFilter = computed(() => Boolean(keyword.value.trim() || categoryFilter.value || statusFilter.value))

async function load(showToast = false) {
  if (!showToast) loading.value = true
  error.value = ''
  try {
    board.value = await echoBoardApi.list()
    if (showToast) toast.success('回声广场已刷新')
  } catch (e) {
    error.value = e.message || '回声广场暂时没有加载出来'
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

function clearFilters() {
  keyword.value = ''
  categoryFilter.value = ''
  statusFilter.value = ''
}

function openComposer(ticket) {
  activeTicket.value = ticket
  note.value = ''
  submitError.value = ''
  success.value = null
  selectedVoice.value = null
  voiceError.value = ''
  voiceUploading.value = false
  if (voiceInput.value) voiceInput.value.value = ''
  document.body.style.overflow = 'hidden'
}

function closeComposer() {
  if (submitting.value || voiceUploading.value) return
  activeTicket.value = null
  success.value = null
  document.body.style.overflow = ''
}

async function onVoiceFile(event) {
  const file = event.target.files && event.target.files[0]
  event.target.value = ''
  if (!file) return
  if (file.size > 25 * 1024 * 1024) {
    voiceError.value = '音频超过 25MB，请换一段更短的录音。'
    return
  }
  voiceError.value = ''
  voiceUploading.value = true
  try {
    const draft = await aiApi.analyzeVoice(file)
    selectedVoice.value = {
      voiceId: draft.voiceId,
      durationMs: draft.durationMs,
      transcript: draft.transcript,
      fileName: file.name,
    }
    toast.success('原声已经听写完成，发出共鸣时会一起汇入主工单')
  } catch (e) {
    voiceError.value = e.message || '这段原声暂时没有听清，可以换一段或只发文字共鸣'
  } finally {
    voiceUploading.value = false
  }
}

function removeVoice() {
  if (voiceUploading.value) return
  selectedVoice.value = null
  voiceError.value = ''
}

async function submitResonance() {
  if (!activeTicket.value || submitting.value || voiceUploading.value) return
  submitError.value = ''
  submitting.value = true
  const target = activeTicket.value
  const payload = { note: note.value.trim() || null }
  if (selectedVoice.value) payload.voiceId = selectedVoice.value.voiceId
  try {
    success.value = await ticketApi.resonate(target.id, payload)
    toast.success(`共鸣已汇入 ${target.ticketNo}，没有新建重复工单`)
    await load(false)
  } catch (e) {
    submitError.value = e.message || '共鸣暂时没有送达，请稍后再试'
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  await load(false)
  if (loading.value && !board.value) loading.value = false
})
</script>

<template>
  <div class="page-wrap echo-plaza-page">
    <header class="page-head plaza-page-head">
      <div>
        <p class="plaza-eyebrow"><RadioTower :size="14" :stroke-width="1.9" />ECHO COMMONS · 报修人的回声广场</p>
        <h1 class="page-title">回声广场</h1>
        <p class="page-sub">不用先想怎么报修。先看看，有没有一件事，正好也是你遇到的。</p>
      </div>
      <div class="page-actions">
        <span v-if="board" class="updated-time">广场更新于 {{ board.generatedAt }}</span>
        <button class="btn btn-secondary" type="button" :disabled="refreshing || loading" @click="refresh">
          <RotateCw :size="16" :class="{ spin: refreshing }" />{{ refreshing ? '刷新中' : '刷新' }}
        </button>
        <router-link to="/report" class="btn btn-primary"><AudioLines :size="17" />我有新问题 · 去报修</router-link>
      </div>
    </header>

    <section class="plaza-hero">
      <div class="plaza-hero-rings" aria-hidden="true"><i></i><i></i><i></i><span><RadioTower :size="31" :stroke-width="1.6" /></span></div>
      <div class="plaza-hero-copy">
        <p class="hero-kicker">先别急着再报一次</p>
        <h2>有些问题，<em>不止你一个人遇到。</em></h2>
        <p>这里陈列着校园里仍在办理的真实报修。如果其中一件正好说中了你看到的现场，不用再开一张重复票——留下一句话，或者带上你的原声，让“我也遇到了”被调度员和维修师傅听见。</p>
      </div>
      <div v-if="board" class="plaza-hero-stats">
        <div><strong>{{ board.openCount }}</strong><span>件仍在办理</span></div>
        <div class="rose"><strong>{{ board.totalResonances }}</strong><span>声共鸣已在场</span></div>
        <div class="gold"><strong>{{ board.waitingForYou }}</strong><span>件等待你的回声</span></div>
      </div>
    </section>

    <div class="plaza-finder">
      <label class="finder-search">
        <Search :size="18" :stroke-width="1.8" />
        <input v-model="keyword" type="search" placeholder="搜地点、现象或票号，例如：图书馆 漏水" aria-label="搜索回声广场" />
        <button v-if="keyword" type="button" aria-label="清空搜索" @click="keyword = ''"><X :size="14" /></button>
      </label>
      <div class="finder-selects">
        <select v-model="categoryFilter" class="select finder-select" aria-label="按故障类型筛选">
          <option value="">全部故障类型</option>
          <option v-for="c in categoryOptions" :key="c.code" :value="c.code">{{ c.name }}</option>
        </select>
        <select v-model="statusFilter" class="select finder-select" aria-label="按工单状态筛选">
          <option value="">全部在办状态</option>
          <option value="PENDING_DISPATCH">待派单 · 还在等师傅</option>
          <option value="PROCESSING">处理中 · 师傅已接单</option>
          <option value="PENDING_ACCEPTANCE">待验收 · 快修好了</option>
        </select>
      </div>
      <div class="finder-sort" role="group" aria-label="排序">
        <button type="button" :class="{ on: sortBy === 'resonance' }" @click="sortBy = 'resonance'">共鸣最多</button>
        <button type="button" :class="{ on: sortBy === 'urgency' }" @click="sortBy = 'urgency'">最需要关注</button>
      </div>
    </div>

    <div v-if="loading" class="plaza-grid">
      <div v-for="n in 4" :key="n" class="plaza-card plaza-skeleton"><div class="skeleton" style="width: 34%; height: 13px;"></div><div class="skeleton" style="width: 75%; height: 23px; margin-top: 16px;"></div><div class="skeleton" style="width: 100%; height: 46px; margin-top: 14px;"></div><div class="skeleton" style="width: 52%; height: 35px; margin-top: 18px;"></div></div>
    </div>

    <div v-else-if="error" class="panel plaza-error">
      <CircleAlert :size="30" :stroke-width="1.6" />
      <h2>回声广场暂时有点安静</h2>
      <p>{{ error }}</p>
      <button class="btn btn-secondary" type="button" @click="load()">再听一次</button>
    </div>

    <template v-else-if="board">
      <div class="plaza-result-line">
        <span>广场回声 <strong>{{ filtered.length }}</strong> / {{ board.openCount }} 件</span>
        <span v-if="hasFilter">筛选条件已生效 · <button type="button" @click="clearFilters">看看全部在办</button></span>
        <span v-else>按真实在办与共鸣排序 · 不展示报修人姓名与联系方式</span>
      </div>

      <div v-if="!filtered.length" class="panel plaza-empty">
        <SearchX :size="33" :stroke-width="1.5" />
        <h2>这一组暂时没有回声</h2>
        <p>换一个地点或关键词试试，或者直接去报修你遇到的新问题。</p>
        <div><button v-if="hasFilter" class="btn btn-secondary" type="button" @click="clearFilters">清空筛选</button><router-link to="/report" class="btn btn-primary">去新建报修 <ArrowRight :size="15" /></router-link></div>
      </div>

      <div v-else class="plaza-grid">
        <article v-for="item in filtered" :key="item.id" class="plaza-card" :class="{ mine: item.mine, resonated: item.resonated }">
          <header class="card-top">
            <div class="card-ids"><span class="card-no">{{ item.ticketNo }}</span><UrgencyLabel :urgency="item.urgency" /></div>
            <StatusBadge :status="item.status" />
          </header>
          <h3>{{ item.title }}</h3>
          <p class="card-desc">{{ item.description }}</p>
          <div class="card-meta">
            <span><MapPin :size="13" />{{ item.locationName }}</span>
            <span><Clock3 :size="13" />{{ relativeTime(item.createdAt) }}提交</span>
            <span><component :is="categoryIcon(item.categoryCode)" :size="13" />{{ item.categoryName }}</span>
          </div>
          <div class="echo-meter">
            <div class="meter-orb" :class="{ live: item.resonanceCount > 0 }" aria-hidden="true"><i></i><i></i><Waves :size="17" /></div>
            <div class="meter-copy">
              <strong v-if="item.resonanceCount > 0">已有 {{ item.resonanceCount }} 声共鸣</strong>
              <strong v-else class="quiet">还没有人发声，等第一声共鸣</strong>
              <span v-if="item.echoCount > 0">另有 {{ item.echoCount }} 条重复回声已聚合</span>
              <span v-else>如果你也遇到，这一声从你开始</span>
            </div>
            <span v-if="item.resonated" class="you-badge"><CheckCircle2 :size="14" />其中一声是你</span>
            <span v-else-if="item.mine" class="mine-badge">我报过的</span>
          </div>
          <footer class="card-actions">
            <button v-if="item.canResonate" type="button" class="btn plaza-cta" @click="openComposer(item)">
              <RadioTower :size="17" :stroke-width="1.9" />我也遇到了 <span>· 发一声共鸣</span><ArrowRight :size="16" />
            </button>
            <router-link v-else-if="item.resonated" :to="`/tickets/${item.id}`" class="btn btn-secondary plaza-view-link">看看我共鸣的主工单 <ArrowRight :size="15" /></router-link>
            <router-link v-else :to="`/tickets/${item.id}`" class="btn btn-secondary plaza-view-link">这是我报过的 · 查看进度 <ArrowRight :size="15" /></router-link>
            <span class="action-note">{{ item.canResonate ? '不必新建重复票 · 可只发一句话' : '你的声音已经在这里' }}</span>
          </footer>
        </article>
      </div>

      <div class="plaza-invite-new">
        <div class="invite-icon"><Sparkles :size="21" :stroke-width="1.7" /></div>
        <div><strong>没有找到你的那一声？</strong><p>如果你遇到了新的问题，仍可以语音或文字报修；AI 整理初稿后，也会在“回声站”里优先提示相似在办工单。</p></div>
        <router-link to="/report" class="btn btn-secondary">带着一段语音去报修 <ArrowRight :size="15" /></router-link>
      </div>
    </template>

    <Teleport to="body">
      <Transition name="plaza-sheet">
        <div v-if="activeTicket" class="plaza-mask" @click.self="closeComposer">
          <section class="plaza-dialog" role="dialog" aria-modal="true" :aria-label="success ? '共鸣成功' : '发出一声共鸣'">
            <button type="button" class="dialog-close icon-btn" aria-label="关闭" :disabled="submitting || voiceUploading" @click="closeComposer"><X :size="20" /></button>

            <template v-if="!success">
              <div class="dialog-head">
                <div class="dialog-orb" aria-hidden="true"><i></i><i></i><i></i><RadioTower :size="27" :stroke-width="1.6" /></div>
                <div>
                  <p class="dialog-kicker">发出一声共鸣</p>
                  <h2>“我也遇到了。”</h2>
                  <p>你不需要再建一张重复票。你的这句话，会作为一声作证汇入现有的主工单。</p>
                </div>
              </div>
              <div class="dialog-ticket">
                <div><span>{{ activeTicket.ticketNo }}</span><StatusBadge :status="activeTicket.status" /></div>
                <strong>{{ activeTicket.title }}</strong>
                <p>{{ activeTicket.description }}</p>
                <small><MapPin :size="12" />{{ activeTicket.locationName }} · 已有 {{ activeTicket.resonanceCount }} 声共鸣、{{ activeTicket.echoCount }} 条并单回声</small>
              </div>
              <label class="field dialog-note">
                <span class="field-label">补上一句现场情况 <small>{{ note.length }} / 200 · 不写也可发出</small></span>
                <textarea v-model="note" class="textarea" rows="3" maxlength="200" placeholder="例如：我也看到三楼的积水漫到走廊了，下午上课的同学都在绕行。" :disabled="submitting"></textarea>
              </label>
              <div class="dialog-voice">
                <div class="dialog-voice-copy">
                  <strong><AudioWaveform :size="16" />再加一段原声 <small>可选</small></strong>
                  <p>让作证更有温度。AI 只负责听写成文字，原声会随这声共鸣真实汇入主工单，<b>不新建工单</b>。</p>
                </div>
                <input ref="voiceInput" type="file" accept="audio/*,.wav,.mp3,.m4a,.webm,.ogg" hidden @change="onVoiceFile" />
                <button v-if="!selectedVoice" type="button" class="btn btn-secondary btn-sm voice-select-btn" :disabled="voiceUploading || submitting" @click="voiceInput?.click()">
                  <LoaderCircle v-if="voiceUploading" :size="15" class="spin" /><Upload v-else :size="15" />{{ voiceUploading ? '正在听写原声…' : '选择一段原声' }}
                </button>
                <div v-else class="voice-picked">
                  <div class="voice-picked-head"><span><CheckCircle2 :size="15" /><strong>原声已听写</strong>{{ formatDurationMs(selectedVoice.durationMs) }} · {{ selectedVoice.fileName }}</span><button type="button" @click="removeVoice" :disabled="submitting">移除</button></div>
                  <p>“{{ selectedVoice.transcript }}”</p>
                </div>
                <p v-if="voiceError" class="form-error"><CircleAlert :size="15" />{{ voiceError }}</p>
              </div>
              <p v-if="submitError" class="form-error dialog-error" role="alert"><CircleAlert :size="15" />{{ submitError }}</p>
              <div class="dialog-actions">
                <button type="button" class="btn btn-secondary" :disabled="submitting || voiceUploading" @click="closeComposer">先不打扰</button>
                <button type="button" class="btn btn-primary dialog-submit" :disabled="submitting || voiceUploading" @click="submitResonance">
                  <LoaderCircle v-if="submitting" :size="17" class="spin" /><Send v-else :size="16" />{{ submitting ? '正在把声音汇入…' : selectedVoice ? '带上原声 · 发出共鸣' : '发出这声共鸣' }}
                </button>
              </div>
              <p class="dialog-foot">原报修人仍保留验收权；你可以在“我的报修”里持续看到这张主工单与最终回应。</p>
            </template>

            <template v-else>
              <div class="dialog-success">
                <div class="success-rings" aria-hidden="true"><i></i><i></i><i></i><span><CheckCircle2 :size="35" :stroke-width="1.6" /></span></div>
                <p class="dialog-kicker">共鸣已抵达</p>
                <h2>你的这声「我也遇到了」，<br />已经有人听见。</h2>
                <p class="dialog-success-desc">这句话{{ selectedVoice ? '和你的原声' : '' }}已成为 <strong>{{ success.ticketNo }}</strong> 的第 {{ success.resonanceCount }} 声共鸣。没有新建重复工单，只有一份关切汇入了正在处理的那一张。</p>
                <blockquote v-if="note.trim()">“{{ note.trim() }}”<small>—— {{ auth.user?.displayName }}</small></blockquote>
                <div class="dialog-success-facts"><div><span>声音去向</span><strong>{{ success.ticketNo }}</strong></div><div><span>此刻共鸣</span><strong>{{ success.resonanceCount }} 声</strong></div><div><span>{{ selectedVoice ? '附带原声' : '作证方式' }}</span><strong>{{ selectedVoice ? formatDurationMs(selectedVoice.durationMs) : '一句话' }}</strong></div></div>
                <div class="dialog-actions">
                  <button type="button" class="btn btn-secondary" @click="closeComposer">继续逛回声广场</button>
                  <router-link :to="`/tickets/${success.id}`" class="btn btn-primary dialog-submit" @click="closeComposer">去看看主工单 <ArrowRight :size="16" /></router-link>
                </div>
                <p class="dialog-foot">未新建工单。我们已把这份参与记入主工单的共鸣回声与时间线。</p>
              </div>
            </template>
          </section>
        </div>
      </Transition>
    </Teleport>
  </div>
</template>

<style scoped>
.echo-plaza-page { max-width: 1420px; }
.plaza-page-head { align-items: flex-end; }
.plaza-eyebrow { display: inline-flex; align-items: center; gap: 6px; color: var(--amber-deep); font-size: 11px; font-weight: 700; letter-spacing: .11em; margin-bottom: 7px; }
.plaza-page-head .page-actions { padding-bottom: 5px; }
.plaza-page-head .page-actions .btn { min-height: 39px; font-size: 12.5px; text-decoration: none; }

.plaza-hero { position: relative; overflow: hidden; display: flex; align-items: center; gap: 25px; padding: 27px 29px; margin-bottom: 17px; border-radius: 21px; color: #f8f1df; border: 1px solid #28574a; background: radial-gradient(circle at 91% 12%, rgba(240, 174, 91, .29), transparent 29%), radial-gradient(circle at 9% 100%, rgba(117, 183, 155, .18), transparent 35%), linear-gradient(130deg, #194a3e 0%, #123a31 55%, #0c2923 100%); box-shadow: 0 18px 38px rgba(17, 51, 43, .16); }
.plaza-hero::after { content: ""; position: absolute; inset: 0; opacity: .33; pointer-events: none; background-image: radial-gradient(rgba(250, 220, 168, .43) .7px, transparent .85px); background-size: 17px 17px; mask-image: linear-gradient(100deg, transparent 8%, #000 75%); }
.plaza-hero-rings { position: relative; flex-shrink: 0; width: 88px; height: 88px; display: grid; place-items: center; margin-left: 1px; }
.plaza-hero-rings i { position: absolute; border-radius: 50%; border: 1px solid rgba(245, 194, 123, .65); animation: plazaBreath 4.2s ease-out infinite; }
.plaza-hero-rings i:nth-child(1) { inset: 26px; background: #e5a458; border-color: #f4c889; animation-delay: 0s; }
.plaza-hero-rings i:nth-child(2) { inset: 11px; animation-delay: 1s; }
.plaza-hero-rings i:nth-child(3) { inset: -3px; animation-delay: 2s; opacity: .55; }
.plaza-hero-rings span { position: relative; z-index: 1; display: grid; place-items: center; color: #173e34; }
@keyframes plazaBreath { 0% { transform: scale(.78); opacity: .9; } 70% { transform: scale(1.14); opacity: .35; } 100% { transform: scale(1.23); opacity: 0; } }
.plaza-hero-copy { position: relative; z-index: 1; flex: 1; min-width: 0; }
.hero-kicker { color: #f4c27c; font-size: 10.5px; font-weight: 700; letter-spacing: .12em; margin-bottom: 4px; }
.plaza-hero h2 { color: #fff8e8; font-family: var(--font-serif); font-size: clamp(25px, 2.35vw, 33px); font-weight: 700; line-height: 1.38; letter-spacing: -.015em; }
.plaza-hero h2 em { color: #ffd58f; font-style: normal; }
.plaza-hero-copy > p:last-child { color: #b9d0c4; font-size: 12.5px; line-height: 1.85; max-width: 720px; margin-top: 7px; }
.plaza-hero-stats { position: relative; z-index: 1; flex-shrink: 0; display: flex; gap: 7px; }
.plaza-hero-stats div { width: 97px; padding: 13px 8px 11px; text-align: center; border-radius: 12px; background: rgba(7, 30, 25, .25); border: 1px solid rgba(218, 236, 218, .14); }
.plaza-hero-stats strong { display: block; color: #ffe3aa; font-family: var(--font-serif); font-size: 31px; line-height: 1.05; font-weight: 700; font-variant-numeric: tabular-nums; }
.plaza-hero-stats span { display: block; margin-top: 4px; color: #aac5b6; font-size: 9.5px; white-space: nowrap; }
.plaza-hero-stats .rose strong { color: #ffc4aa; } .plaza-hero-stats .gold { background: rgba(224, 153, 77, .17); border-color: rgba(242, 186, 112, .32); }

.plaza-finder { display: flex; flex-wrap: wrap; align-items: center; gap: 9px; padding: 11px 13px; margin-bottom: 12px; border-radius: 15px; border: 1px solid #ded5c3; background: #fffdf8; box-shadow: 0 6px 16px rgba(24, 53, 43, .045); }
.finder-search { flex: 1 1 250px; min-width: 220px; display: flex; align-items: center; gap: 7px; height: 39px; padding: 0 11px; color: #8a9186; background: #f8f4ea; border: 1px solid #e5dccb; border-radius: 9px; transition: border-color .2s, box-shadow .2s; }
.finder-search:focus-within { border-color: #c89655; box-shadow: 0 0 0 3px rgba(216, 138, 55, .11); }
.finder-search input { flex: 1; min-width: 0; height: 100%; border: 0; outline: none; color: var(--ink); background: transparent; font: inherit; font-size: 13px; }
.finder-search input::placeholder { color: #9ca095; }
.finder-search button { display: grid; place-items: center; padding: 3px; color: #8f917f; border: 0; background: transparent; cursor: pointer; border-radius: 50%; }
.finder-search kbd { font-family: inherit; font-size: 10px; color: #b0a998; }
.finder-selects { display: flex; gap: 7px; }
.finder-select { height: 39px; min-width: 143px; max-width: 192px; padding-top: 0; padding-bottom: 0; padding-left: 11px; font-size: 12px; background-color: #fbf8f0; border-color: #e1d7c4; border-radius: 9px; color: #536158; }
.finder-sort { display: inline-flex; gap: 2px; padding: 3px; border-radius: 9px; background: #f3ede0; }
.finder-sort button { border: 0; background: transparent; border-radius: 6px; padding: 7px 10px; color: #8b806c; font-size: 11px; font-weight: 650; white-space: nowrap; cursor: pointer; }
.finder-sort button.on { color: #244f40; background: #fffdf7; box-shadow: 0 2px 6px rgba(45, 60, 48, .1); }

.plaza-result-line { display: flex; justify-content: space-between; gap: 12px; margin: 0 2px 11px; color: #8e8b7f; font-size: 11px; }
.plaza-result-line strong { color: var(--green); font-size: 13px; }
.plaza-result-line button { padding: 0; color: var(--amber-deep); border: 0; background: transparent; font: inherit; font-weight: 650; cursor: pointer; }
.plaza-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 13px; align-items: stretch; }
.plaza-card { display: flex; flex-direction: column; min-width: 0; padding: 18px 19px 15px; border-radius: 16px; background: #fffdf8; border: 1px solid #ded5c3; box-shadow: 0 7px 19px rgba(27, 49, 42, .045); transition: transform .22s var(--ease), box-shadow .22s, border-color .22s; }
.plaza-card:hover { transform: translateY(-2px); border-color: #d9c7a9; box-shadow: 0 12px 24px rgba(27, 49, 42, .08); }
.plaza-card.mine { background: #f8fbf7; border-color: #d5e2d8; }
.plaza-card.resonated { background: #fffaf5; border-color: #e7c9b9; box-shadow: 0 7px 19px rgba(116, 61, 46, .07); }
.plaza-skeleton { min-height: 270px; }
.card-top { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.card-ids { display: flex; flex-wrap: wrap; align-items: center; gap: 7px; }
.card-no { color: #8e5a22; font-family: Consolas, monospace; font-size: 10.5px; font-weight: 650; letter-spacing: .01em; }
.plaza-card h3 { margin-top: 12px; color: #193d32; font-family: var(--font-serif); font-size: 21px; line-height: 1.45; font-weight: 700; letter-spacing: -.01em; text-wrap: balance; }
.card-desc { margin-top: 7px; color: #5c6a61; font-size: 12.5px; line-height: 1.82; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.card-meta { display: flex; flex-wrap: wrap; align-items: center; gap: 4px 13px; margin-top: 9px; color: #8c8d80; font-size: 10.5px; }
.card-meta span { display: inline-flex; align-items: center; gap: 3px; }
.echo-meter { display: flex; align-items: center; gap: 10px; margin-top: auto; padding: 14px 0 12px; }
.meter-orb { position: relative; flex-shrink: 0; width: 37px; height: 37px; display: grid; place-items: center; color: #8a998f; border: 1px solid #d8ded4; background: #f4f6f0; border-radius: 50%; }
.meter-orb.live { color: #955443; border-color: #e7bfae; background: #fae7dd; }
.meter-orb i { position: absolute; inset: -1px; border-radius: 50%; border: 1px solid rgba(200, 119, 96, .58); animation: plazaBreath 3.8s ease-out infinite; }
.meter-orb i:nth-child(2) { animation-delay: 1.5s; }
.meter-orb svg { position: relative; z-index: 1; }
.meter-copy { min-width: 0; flex: 1; display: flex; flex-direction: column; gap: 2px; }
.meter-copy strong { color: #8f4637; font-size: 12.5px; font-weight: 700; }
.meter-copy strong.quiet { color: #6e8177; font-weight: 600; }
.meter-copy span { color: #8f8c7d; font-size: 10.5px; }
.you-badge, .mine-badge { flex-shrink: 0; display: inline-flex; align-items: center; gap: 3px; padding: 3px 6px; border-radius: 5px; font-size: 9.5px; font-weight: 650; white-space: nowrap; }
.you-badge { color: #914938; background: #fae5da; } .mine-badge { color: #557465; background: #eaf2eb; }
.card-actions { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; padding-top: 11px; border-top: 1px dashed #ebdfcc; }
.card-actions .btn { height: 38px; min-height: 38px; padding: 0 14px; border-radius: 9px; font-size: 12px; text-decoration: none; white-space: nowrap; }
.plaza-cta { background: linear-gradient(180deg, #f3c27c, #e2a051); color: #22382e; border: 1px solid #d6974a; font-weight: 700; box-shadow: 0 4px 10px rgba(173, 104, 32, .18); }
.plaza-cta span { font-weight: 550; color: #604524; }
.plaza-cta:hover:not(:disabled) { background: linear-gradient(180deg, #f8ce8c, #e9a959); transform: translateY(-1px); }
.plaza-view-link { color: #315e4f; }
.action-note { color: #9c9789; font-size: 10px; }
.plaza-invite-new { display: flex; align-items: center; gap: 12px; margin-top: 17px; padding: 14px 16px; border-radius: 14px; border: 1px dashed #d4dccf; background: #f8faf5; }
.invite-icon { flex-shrink: 0; display: grid; place-items: center; width: 37px; height: 37px; color: #467666; background: #e8f0e9; border-radius: 10px; }
.plaza-invite-new > div:nth-child(2) { flex: 1; min-width: 0; }
.plaza-invite-new strong { color: #2e5345; font-size: 12.5px; }
.plaza-invite-new p { margin-top: 2px; color: #79887e; font-size: 11px; line-height: 1.7; }
.plaza-invite-new .btn { flex-shrink: 0; height: 35px; min-height: 35px; font-size: 11.5px; text-decoration: none; }
.plaza-error, .plaza-empty { display: flex; flex-direction: column; align-items: center; gap: 9px; padding: 36px 22px; text-align: center; color: #8c6e54; }
.plaza-error h2, .plaza-empty h2 { color: var(--ink); font-family: var(--font-serif); font-size: 22px; }
.plaza-error p, .plaza-empty p { color: var(--muted); font-size: 12.5px; line-height: 1.7; max-width: 390px; }
.plaza-empty > svg { color: #b4ac99; }
.plaza-empty > div { display: flex; gap: 8px; margin-top: 6px; }
.plaza-empty .btn { text-decoration: none; }

/* Resonance composer dialog */
.plaza-mask { position: fixed; inset: 0; z-index: 140; display: grid; place-items: center; padding: 22px; background: rgba(12, 32, 27, .60); backdrop-filter: blur(4px); overflow-y: auto; }
.plaza-dialog { position: relative; width: min(650px, 100%); max-height: calc(100vh - 44px); overflow-y: auto; padding: 27px 28px 20px; color: var(--ink); border-radius: 22px; background: #fffdf8; border: 1px solid #e1d6c1; box-shadow: 0 34px 90px rgba(6, 24, 20, .38); }
.dialog-close { position: absolute; z-index: 2; top: 14px; right: 14px; width: 33px; height: 33px; color: #716d60; border: 1px solid #e4dac7; background: #fbf7ed; }
.dialog-close:hover:not(:disabled) { color: var(--ink); border-color: #cfbe9f; }
.dialog-head { display: flex; align-items: flex-start; gap: 15px; padding-right: 24px; }
.dialog-orb { position: relative; flex-shrink: 0; width: 62px; height: 62px; display: grid; place-items: center; color: #fff6e6; border-radius: 50%; background: linear-gradient(140deg, #286554, #123e34); box-shadow: 0 7px 16px rgba(25, 75, 61, .22); }
.dialog-orb i { position: absolute; border: 1px solid rgba(214, 161, 88, .62); border-radius: 50%; animation: plazaBreath 3.5s ease-out infinite; }
.dialog-orb i:nth-child(1) { inset: -6px; animation-delay: 0s; } .dialog-orb i:nth-child(2) { inset: -12px; animation-delay: .8s; opacity: .6; } .dialog-orb i:nth-child(3) { inset: -18px; animation-delay: 1.6s; opacity: .35; }
.dialog-orb svg { position: relative; z-index: 1; }
.dialog-kicker { color: #aa6a2a; font-size: 10.5px; font-weight: 700; letter-spacing: .1em; margin-bottom: 4px; }
.dialog-head h2 { color: #173f35; font-family: var(--font-serif); font-size: 29px; line-height: 1.3; font-weight: 700; letter-spacing: -.015em; }
.dialog-head p:last-child { margin-top: 5px; color: #7a8075; font-size: 12px; line-height: 1.78; }
.dialog-ticket { margin-top: 19px; padding: 12px 13px 11px; border-radius: 12px; background: #f8f2e6; border: 1px solid #eadcc6; }
.dialog-ticket > div { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.dialog-ticket > div > span { color: #89551e; font-family: Consolas, monospace; font-size: 10.5px; font-weight: 650; }
.dialog-ticket > strong { display: block; margin-top: 6px; color: #263f36; font-size: 13.5px; line-height: 1.5; font-weight: 680; }
.dialog-ticket > p { margin-top: 3px; color: #6d756b; font-size: 11px; line-height: 1.7; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.dialog-ticket > small { display: flex; align-items: center; gap: 3px; margin-top: 6px; color: #8c8b7b; font-size: 10px; }
.dialog-note { margin-top: 15px; }
.dialog-note .field-label { color: #4d5e55; }
.dialog-note textarea { min-height: 82px; resize: vertical; font-size: 13px; background: #fffefa; border-color: #e1d8c8; }
.dialog-voice { margin-top: 12px; padding: 11px 12px 10px; border-radius: 11px; border: 1px dashed #d9c9ae; background: #fcf8ef; }
.dialog-voice-copy strong { display: flex; align-items: center; gap: 5px; color: #75552d; font-size: 11.5px; font-weight: 700; }
.dialog-voice-copy strong small { font-size: 9.5px; font-weight: 500; color: #9b8d78; }
.dialog-voice-copy p { margin-top: 3px; color: #8b816f; font-size: 10.5px; line-height: 1.7; }
.dialog-voice-copy p b { color: #77552e; font-weight: 650; }
.voice-select-btn { margin-top: 8px; height: 32px; min-height: 32px; padding: 0 11px; font-size: 11px; }
.voice-picked { margin-top: 8px; padding: 8px 9px 7px; border-radius: 8px; background: #eef6ef; border: 1px solid #d5e5d8; color: #315e4f; }
.voice-picked-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; font-size: 10px; color: #698376; }
.voice-picked-head > span { display: flex; align-items: center; flex-wrap: wrap; gap: 4px; }
.voice-picked-head strong { color: #2d6150; font-weight: 700; }
.voice-picked-head button { border: 0; background: transparent; padding: 0; color: #9a8370; cursor: pointer; font-size: 10px; text-decoration: underline; text-underline-offset: 2px; }
.voice-picked p { margin-top: 4px; color: #4f675d; font-family: var(--font-serif); font-size: 12px; line-height: 1.7; }
.dialog-voice .form-error { margin-top: 7px; font-size: 11px; }
.dialog-error { margin-top: 10px; }
.dialog-actions { display: flex; justify-content: flex-end; flex-wrap: wrap; gap: 8px; margin-top: 17px; }
.dialog-actions .btn { height: 41px; min-height: 41px; font-size: 12.5px; border-radius: 9px; text-decoration: none; }
.dialog-submit { min-width: 160px; font-weight: 650; }
.dialog-foot { margin-top: 11px; color: #9b9688; font-size: 10px; line-height: 1.7; text-align: center; }

.dialog-success { display: flex; flex-direction: column; align-items: center; text-align: center; padding-top: 5px; }
.success-rings { position: relative; width: 117px; height: 117px; display: grid; place-items: center; margin-bottom: 5px; }
.success-rings i { position: absolute; border-radius: 50%; border: 1px solid #dca058; opacity: .55; }
.success-rings i:nth-child(1) { inset: 24px; background: #fdf2df; } .success-rings i:nth-child(2) { inset: 11px; opacity: .36; } .success-rings i:nth-child(3) { inset: 0; opacity: .2; }
.success-rings span { position: relative; z-index: 1; width: 62px; height: 62px; display: grid; place-items: center; border-radius: 50%; color: #fff5df; background: linear-gradient(145deg, #286a58, #143f35); box-shadow: 0 9px 20px rgba(22, 71, 59, .23); }
.dialog-success .dialog-kicker { color: #a45f22; }
.dialog-success h2 { color: #1d3f35; font-family: var(--font-serif); font-size: 27px; line-height: 1.5; font-weight: 700; letter-spacing: -.015em; }
.dialog-success-desc { max-width: 460px; margin-top: 8px; color: #737f75; font-size: 12.5px; line-height: 1.85; }
.dialog-success-desc strong { color: #86521e; font-family: Consolas, monospace; font-size: .94em; }
.dialog-success blockquote { width: 100%; max-width: 465px; margin-top: 13px; padding: 10px 14px; border-radius: 10px; background: #fcf0dd; border: 1px solid #efd5aa; color: #674c2c; font-family: var(--font-serif); font-size: 14px; line-height: 1.7; text-align: left; }
.dialog-success blockquote small { display: block; margin-top: 2px; color: #9c7b55; font-family: var(--font-sans); font-size: 10px; text-align: right; }
.dialog-success-facts { display: grid; grid-template-columns: repeat(3, 1fr); width: 100%; max-width: 465px; margin-top: 12px; border: 1px solid #e9dfce; border-radius: 10px; overflow: hidden; background: #fdfaf3; }
.dialog-success-facts div { padding: 9px 6px 8px; border-right: 1px solid #e9dfce; }
.dialog-success-facts div:last-child { border-right: 0; }
.dialog-success-facts span { display: block; color: #928d7e; font-size: 9.5px; }
.dialog-success-facts strong { display: block; margin-top: 3px; color: #375449; font-family: Consolas, monospace; font-size: 11px; font-weight: 650; }
.dialog-success .dialog-actions { justify-content: center; }
.plaza-sheet-enter-active, .plaza-sheet-leave-active { transition: opacity .2s var(--ease); } .plaza-sheet-enter-active .plaza-dialog, .plaza-sheet-leave-active .plaza-dialog { transition: transform .24s var(--ease); } .plaza-sheet-enter-from, .plaza-sheet-leave-to { opacity: 0; } .plaza-sheet-enter-from .plaza-dialog, .plaza-sheet-leave-to .plaza-dialog { transform: translateY(13px) scale(.99); }

@media (max-width: 1120px) { .plaza-hero { flex-wrap: wrap; } .plaza-hero-stats { margin-left: auto; } .finder-selects { flex: 1; } .finder-select { flex: 1; } }
@media (max-width: 760px) { .plaza-page-head { align-items: flex-start; } .plaza-page-head .page-actions { align-self: flex-start; } .plaza-hero { padding: 19px 17px; gap: 12px; } .plaza-hero-rings { width: 65px; height: 65px; } .plaza-hero h2 { font-size: 24px; } .plaza-hero-stats { width: 100%; margin-left: 0; } .plaza-hero-stats div { flex: 1; min-width: 0; padding: 9px 3px; } .plaza-hero-stats strong { font-size: 25px; } .plaza-grid { grid-template-columns: 1fr; } .plaza-finder { padding: 9px; } .finder-selects { flex-basis: 100%; } .finder-sort { flex: 1; } .finder-sort button { flex: 1; } .plaza-result-line { flex-direction: column; gap: 3px; } .plaza-invite-new { flex-wrap: wrap; } .plaza-invite-new .btn { margin-left: 48px; } .plaza-dialog { padding: 21px 17px 17px; border-radius: 18px; } .dialog-head h2 { font-size: 25px; } .dialog-actions .btn { flex: 1; min-width: 125px; } .dialog-success h2 { font-size: 23px; } .dialog-success-facts strong { font-size: 10px; } }
@media (prefers-reduced-motion: reduce) { .plaza-hero-rings i, .meter-orb i, .dialog-orb i { animation: none; opacity: .45; } .plaza-card { transition: none; } }
</style>
