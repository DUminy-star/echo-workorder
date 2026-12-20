<script setup>
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  RotateCw,
  MapPin,
  UserRound,
  Wrench,
  CalendarClock,
  Sparkles,
  AudioLines,
  MessageSquareText,
  Send,
  ShieldAlert,
  Clock3,
  BadgeCheck,
  CheckCircle2,
  Star,
  RotateCcw,
  Hammer,
  Mic,
  Square,
  Upload,
  X,
  LoaderCircle,
  CircleAlert,
  ArrowRight,
  PenLine,
  ClipboardList,
  History,
  Check,
  BadgeInfo,
  Inbox,
  Layers,
  Merge,
  BookOpen,
  Clipboard,
  Waves,
  Quote,
  RadioTower,
} from 'lucide-vue-next'
import StatusBadge from '../components/StatusBadge.vue'
import UrgencyLabel from '../components/UrgencyLabel.vue'
import VoicePlayer from '../components/VoicePlayer.vue'
import EchoPostcard from '../components/EchoPostcard.vue'
import EchoActionBrief from '../components/EchoActionBrief.vue'
import EchoRecheck from '../components/EchoRecheck.vue'
import { aiApi, ticketApi } from '../api'
import { useAuthStore } from '../stores/auth'
import { useToastStore } from '../stores/toast'
import { useVoiceRecorder } from '../composables/useVoiceRecorder'
import { categoryIcon, eventIcon } from '../utils/ui'
import {
  STATUS_META,
  EVENT_META,
  VOICE_KIND_LABEL,
  formatDateTime,
  formatFullTime,
  formatMinutes,
  formatDurationMs,
  formatTimer,
  relativeTime,
  initials,
} from '../utils/format'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const toast = useToastStore()

const ticket = ref(null)
const loading = ref(true)
const error = ref('')
const refreshing = ref(false)

const suggestions = ref([])
const suggestionsLoading = ref(false)
const suggestionsError = ref('')
const actionLoading = ref('')
const dispatchNote = ref('')
const dispatchError = ref('')
const mergeCandidates = ref([])
const mergeLoading = ref(false)
const mergeError = ref('')
const mergingTargetId = ref(null)
const similarCases = ref([])
const similarCasesLoading = ref(false)
const similarCasesError = ref('')

const commentText = ref('')
const commentError = ref('')
const addingComment = ref(false)

const rating = ref(0)
const hoverRating = ref(0)
const feedback = ref('')
const acceptError = ref('')
const accepting = ref(false)
const showReopen = ref(false)
const reopenReason = ref('')
const reopenError = ref('')
const reopening = ref(false)

const progressMode = ref('text')
const progressText = ref('')
const progressError = ref('')
const progressSubmitting = ref(false)
const progressUploading = ref(false)
const pendingProgressVoice = ref(null)
const progressFileInput = ref(null)
const resolveNote = ref('')
const resolveError = ref('')
const resolving = ref(false)

const isDispatcher = computed(() => auth.role === 'DISPATCHER')
const isReporter = computed(() => auth.role === 'REPORTER')
const isOwnerReporter = computed(() => isReporter.value && ticket.value && ticket.value.reporterId === auth.user?.id)
const myResonance = computed(() => {
  if (!isReporter.value || !ticket.value) return null
  return (ticket.value.resonances || []).find((item) => item.reporterId === auth.user?.id) || null
})
const isTechnician = computed(() => auth.role === 'TECHNICIAN')
const backPath = computed(() => {
  if (isDispatcher.value) return '/dispatch'
  if (isTechnician.value) return '/tasks'
  return '/my-tickets'
})
const backLabel = computed(() => {
  if (isDispatcher.value) return '返回工单调度'
  if (isTechnician.value) return '返回我的任务'
  return '返回我的报修'
})
const statusHint = computed(() => STATUS_META[ticket.value?.status]?.hint || '')
const signalsList = computed(() => {
  const raw = ticket.value?.aiSignals || ''
  return raw.split(/[；;]/).map((s) => s.trim()).filter(Boolean)
})

const stageIndex = computed(() => {
  const s = ticket.value?.status
  if (s === 'PENDING_ACCEPTANCE') return 2
  if (s === 'CLOSED') return 3
  return 1
})
const stageSteps = ['提交报修', '派单处理', '报修人验收', '工单闭环']

const canSuggest = computed(() => isDispatcher.value && ticket.value
  && (ticket.value.status === 'PENDING_DISPATCH' || ticket.value.status === 'PROCESSING'))
const canComment = computed(() => ticket.value && !['CLOSED', 'MERGED'].includes(ticket.value.status) && !isTechnician.value)
const isAssignedTech = computed(() => isTechnician.value && ticket.value && ticket.value.assigneeId === auth.user?.id)
const canShowHistory = computed(() => (isDispatcher.value || isTechnician.value) && ticket.value
  && (similarCasesLoading.value || Boolean(similarCasesError.value) || similarCases.value.length > 0))
const canShowActionBrief = computed(() => (isDispatcher.value || Boolean(isAssignedTech.value)) && ticket.value
  && ['PROCESSING', 'PENDING_ACCEPTANCE'].includes(ticket.value.status))
const mergedParentPath = computed(() => ticket.value?.mergedIntoId ? `/tickets/${ticket.value.mergedIntoId}` : '')

const ratingHoverValue = computed(() => hoverRating.value || rating.value)
const ratingHint = computed(() => {
  const labels = ['请点击星星评分', '不太满意', '不太满意', '基本满意', '满意', '非常满意']
  return labels[ratingHoverValue.value] || labels[0]
})

async function loadTicket(silent = false) {
  if (!silent) loading.value = true
  error.value = ''
  try {
    ticket.value = await ticketApi.detail(route.params.id)
    if (isDispatcher.value) {
      loadSuggestions()
      loadMergeCandidates()
    }
    if (isDispatcher.value || isTechnician.value) loadSimilarCases()
  } catch (e) {
    error.value = e.message || '工单加载失败'
    if (!silent) ticket.value = null
  } finally {
    if (!silent) loading.value = false
  }
}

async function refreshTicket() {
  if (refreshing.value) return
  refreshing.value = true
  await loadTicket(true)
  refreshing.value = false
  if (!error.value) toast.success('工单已刷新')
}

async function loadSuggestions() {
  if (!canSuggest.value) {
    suggestions.value = []
    return
  }
  suggestionsLoading.value = true
  suggestionsError.value = ''
  try {
    suggestions.value = await ticketApi.suggestions(route.params.id)
  } catch (e) {
    suggestionsError.value = e.message || '派单建议加载失败'
    suggestions.value = []
  } finally {
    suggestionsLoading.value = false
  }
}

async function loadMergeCandidates() {
  mergeCandidates.value = []
  mergeError.value = ''
  if (!isDispatcher.value || !ticket.value || ticket.value.status !== 'PENDING_DISPATCH') return
  mergeLoading.value = true
  try {
    mergeCandidates.value = await ticketApi.mergeCandidates(ticket.value.id)
  } catch (e) {
    mergeError.value = e.message || '回声聚合建议加载失败'
  } finally {
    mergeLoading.value = false
  }
}

async function loadSimilarCases() {
  similarCases.value = []
  similarCasesError.value = ''
  if (!ticket.value || !(isDispatcher.value || isTechnician.value)) return
  similarCasesLoading.value = true
  try {
    similarCases.value = await ticketApi.similarCases(ticket.value.id)
  } catch (e) {
    similarCasesError.value = e.message || '历史回声加载失败'
  } finally {
    similarCasesLoading.value = false
  }
}

async function mergeIntoCandidate(candidate) {
  if (mergingTargetId.value) return
  mergeError.value = ''
  mergingTargetId.value = candidate.id
  try {
    const merged = await ticketApi.merge(ticket.value.id, candidate.id)
    ticket.value = merged
    suggestions.value = []
    mergeCandidates.value = []
    similarCases.value = []
    toast.success(`已并入 ${candidate.ticketNo}，原声与描述已聚合到主工单`)
    window.scrollTo({ top: 0, behavior: 'smooth' })
  } catch (e) {
    mergeError.value = e.message || '并单失败，请刷新后重试'
  } finally {
    mergingTargetId.value = null
  }
}

async function assignTo(suggestion) {
  if (actionLoading.value) return
  dispatchError.value = ''
  actionLoading.value = `assign-${suggestion.technicianId}`
  try {
    const updated = await ticketApi.assign(ticket.value.id, {
      assigneeId: suggestion.technicianId,
      note: dispatchNote.value.trim() || null,
    })
    const wasReassign = Boolean(ticket.value.assigneeId)
    ticket.value = updated
    dispatchNote.value = ''
    toast.success(wasReassign ? `已将工单改派给${suggestion.displayName}` : `已派单给${suggestion.displayName}`)
    await loadSuggestions()
  } catch (e) {
    dispatchError.value = e.message || '派单失败，请重试'
  } finally {
    actionLoading.value = ''
  }
}

async function submitComment() {
  const content = commentText.value.trim()
  if (!content) {
    commentError.value = '请先填写备注内容'
    return
  }
  addingComment.value = true
  commentError.value = ''
  try {
    ticket.value = await ticketApi.comment(ticket.value.id, { content })
    commentText.value = ''
    toast.success('备注已添加')
  } catch (e) {
    commentError.value = e.message || '备注添加失败'
  } finally {
    addingComment.value = false
  }
}

async function acceptTicket() {
  acceptError.value = ''
  if (rating.value < 1) {
    acceptError.value = '请先点击星星选择满意度评分'
    return
  }
  accepting.value = true
  try {
    ticket.value = await ticketApi.accept(ticket.value.id, { rating: rating.value, comment: feedback.value.trim() || null })
    showReopen.value = false
    toast.success('验收完成，工单已闭环')
  } catch (e) {
    acceptError.value = e.message || '验收提交失败'
  } finally {
    accepting.value = false
  }
}

async function reopenTicket() {
  reopenError.value = ''
  if (!reopenReason.value.trim()) {
    reopenError.value = '请说明需要返工的原因'
    return
  }
  reopening.value = true
  try {
    ticket.value = await ticketApi.reopen(ticket.value.id, { reason: reopenReason.value.trim() })
    showReopen.value = false
    reopenReason.value = ''
    rating.value = 0
    feedback.value = ''
    toast.info('已申请返工，工单将退回维修人员继续处理')
  } catch (e) {
    reopenError.value = e.message || '申请返工失败'
  } finally {
    reopening.value = false
  }
}

async function submitProgressText() {
  progressError.value = ''
  const content = progressText.value.trim()
  if (!content) {
    progressError.value = '请先填写这条处理进展'
    return
  }
  progressSubmitting.value = true
  try {
    ticket.value = await ticketApi.progress(ticket.value.id, { content })
    progressText.value = ''
    toast.success('处理进展已记录')
  } catch (e) {
    progressError.value = e.message || '进展记录失败'
  } finally {
    progressSubmitting.value = false
  }
}

async function uploadProgressVoice(file) {
  if (!file || progressUploading.value) return
  if (file.size > 25 * 1024 * 1024) {
    progressError.value = '录音文件超过 25MB，请缩短后重试'
    return
  }
  progressError.value = ''
  progressMode.value = 'voice'
  progressUploading.value = true
  try {
    const data = await aiApi.analyzeVoice(file)
    pendingProgressVoice.value = {
      voiceId: data.voiceId,
      transcript: data.transcript,
      durationMs: data.durationMs,
      elapsedMs: data.elapsedMs,
    }
    toast.success('语音已转写，请确认后记入时间线')
  } catch (e) {
    progressError.value = e.message || '语音转写失败，请重试或改用文字说明'
  } finally {
    progressUploading.value = false
  }
}

async function submitProgressVoice() {
  if (!pendingProgressVoice.value) return
  progressError.value = ''
  progressSubmitting.value = true
  try {
    ticket.value = await ticketApi.progress(ticket.value.id, { voiceId: pendingProgressVoice.value.voiceId })
    pendingProgressVoice.value = null
    toast.success('语音进展已记入时间线')
  } catch (e) {
    progressError.value = e.message || '语音进展提交失败'
  } finally {
    progressSubmitting.value = false
  }
}

function discardPendingVoice() {
  pendingProgressVoice.value = null
  progressError.value = ''
}

function onProgressFile(event) {
  const file = event.target.files && event.target.files[0]
  if (file) uploadProgressVoice(file)
  event.target.value = ''
}

const {
  recording: progressRecording,
  seconds: progressSeconds,
  error: progressRecorderError,
  start: startProgressRecording,
  stop: stopProgressRecording,
  cancel: cancelProgressRecording,
} = useVoiceRecorder((file) => {
  uploadProgressVoice(file)
})

async function toggleProgressRecording() {
  progressError.value = ''
  if (progressRecording.value) {
    stopProgressRecording()
  } else {
    pendingProgressVoice.value = null
    progressMode.value = 'voice'
    await startProgressRecording()
  }
}

function changeProgressMode(next) {
  if (progressMode.value === next || progressUploading.value) return
  if (next === 'text' && progressRecording.value) cancelProgressRecording()
  progressMode.value = next
  progressError.value = ''
}

async function resolveTicket() {
  if (resolving.value || !ticket.value) return
  resolveError.value = ''
  resolving.value = true
  try {
    ticket.value = await ticketApi.resolve(ticket.value.id, { note: resolveNote.value.trim() || null })
    resolveNote.value = ''
    if (progressRecording.value) cancelProgressRecording()
    pendingProgressVoice.value = null
    toast.success('已提交完成，正在等待报修人验收')
    window.scrollTo({ top: 0, behavior: 'smooth' })
  } catch (e) {
    resolveError.value = e.message || '提交完成失败'
  } finally {
    resolving.value = false
  }
}

function resetInteractionState() {
  commentText.value = ''
  commentError.value = ''
  rating.value = 0
  feedback.value = ''
  acceptError.value = ''
  showReopen.value = false
  reopenReason.value = ''
  reopenError.value = ''
  progressText.value = ''
  progressError.value = ''
  pendingProgressVoice.value = null
  resolveNote.value = ''
  resolveError.value = ''
  dispatchNote.value = ''
  dispatchError.value = ''
  progressMode.value = 'text'
  mergeCandidates.value = []
  mergeError.value = ''
  mergeLoading.value = false
  mergingTargetId.value = null
  similarCases.value = []
  similarCasesError.value = ''
  similarCasesLoading.value = false
  if (progressRecording.value) cancelProgressRecording()
}

watch(() => route.params.id, () => {
  resetInteractionState()
  loading.value = true
  ticket.value = null
  loadTicket()
}, { immediate: true })

onBeforeUnmount(() => {
  if (progressRecording.value) cancelProgressRecording()
})
</script>

<template>
  <div class="page-wrap detail-page">
    <div class="detail-topbar">
      <router-link :to="backPath" class="back-link"><ArrowLeft :size="17" />{{ backLabel }}</router-link>
      <button v-if="ticket" class="btn btn-ghost btn-sm refresh-btn" type="button" :disabled="refreshing" @click="refreshTicket">
        <RotateCw :size="15" :class="{ spin: refreshing }" />{{ refreshing ? '刷新中' : '刷新工单' }}
      </button>
    </div>

    <!-- 加载骨架 -->
    <div v-if="loading" class="detail-loading">
      <div class="skeleton" style="width: 250px; height: 18px;"></div>
      <div class="skeleton" style="width: min(680px, 78%); height: 38px; margin-top: 18px;"></div>
      <div class="detail-load-grid">
        <div class="detail-load-main">
          <div v-for="n in 3" :key="n" class="panel load-block">
            <div class="skeleton" style="width: 110px; height: 15px;"></div>
            <div class="skeleton" style="width: 94%; height: 14px; margin-top: 18px;"></div>
            <div class="skeleton" style="width: 79%; height: 14px; margin-top: 10px;"></div>
            <div class="skeleton" style="width: 58%; height: 14px; margin-top: 10px;"></div>
          </div>
        </div>
        <div class="panel load-side">
          <div class="skeleton" style="width: 45%; height: 17px;"></div>
          <div class="skeleton" style="width: 100%; height: 50px; margin-top: 22px;"></div>
          <div class="skeleton" style="width: 100%; height: 120px; margin-top: 16px;"></div>
        </div>
      </div>
    </div>

    <!-- 加载错误 -->
    <div v-else-if="error || !ticket" class="panel detail-error">
      <div class="error-emblem"><CircleAlert :size="32" :stroke-width="1.6" /></div>
      <h2>无法打开这张工单</h2>
      <p>{{ error || '工单不存在或已经不可访问。' }}</p>
      <div class="error-actions">
        <button class="btn btn-secondary" type="button" @click="loadTicket()">重新加载</button>
        <router-link :to="backPath" class="btn btn-primary">回到工作台</router-link>
      </div>
    </div>

    <template v-else>
      <header class="detail-header">
        <div class="detail-label-row">
          <span class="ticket-code">{{ ticket.ticketNo }}</span>
          <UrgencyLabel :urgency="ticket.urgency" />
          <span class="category-tag">
            <component :is="categoryIcon(ticket.categoryCode)" :size="15" :stroke-width="1.85" />{{ ticket.categoryName }}
          </span>
          <span v-if="ticket.safetyFlag" class="safety-tag"><ShieldAlert :size="13" />安全风险</span>
          <span v-if="ticket.source === 'VOICE'" class="source-tag"><AudioLines :size="13" />语音提交</span>
          <span v-if="ticket.echoCount > 0" class="echo-tag"><Layers :size="13" />回声聚合 ×{{ ticket.echoCount }}</span>
          <span v-if="ticket.resonanceCount > 0" class="resonance-tag"><Waves :size="13" />共鸣 ×{{ ticket.resonanceCount }}</span>
          <router-link v-if="ticket.recurrenceOfNo" :to="`/tickets/${ticket.recurrenceOfId}`" class="recurrence-tag"><RotateCcw :size="12" />复发返修 · 原单 {{ ticket.recurrenceOfNo }}</router-link>
        </div>
        <h1>{{ ticket.title }}</h1>
        <div class="detail-meta-line">
          <span><MapPin :size="15" :stroke-width="1.8" />{{ ticket.locationName || ticket.locationText || '地点待确认' }}</span>
          <span><Clock3 :size="15" :stroke-width="1.8" />{{ formatFullTime(ticket.createdAt) }} 提交</span>
          <span v-if="ticket.status === 'MERGED'" class="merged-meta"><Layers :size="15" :stroke-width="1.8" />已并入主工单 {{ ticket.mergedIntoNo }}</span>
          <span v-else-if="ticket.assigneeName"><Wrench :size="15" :stroke-width="1.8" />{{ ticket.assigneeName }} 负责</span>
          <span v-else><UserRound :size="15" :stroke-width="1.8" />等待分配维修人员</span>
        </div>
      </header>

      <!-- v1.5 回声参谋：给已派单的技师／调度员一张逐条有据的到场行动卡 -->
      <EchoActionBrief v-if="canShowActionBrief" :ticket="ticket" />

      <div class="detail-grid">
        <div class="detail-main">
          <!-- 现场描述 -->
          <section class="panel detail-card description-card">
            <div class="card-section-head">
              <div class="section-kicker"><MessageSquareText :size="17" :stroke-width="1.8" />现场描述</div>
              <span class="section-hint">报修人提交的文字记录</span>
            </div>
            <p class="description-text">{{ ticket.description }}</p>
            <div class="fact-grid">
              <div class="fact-item">
                <span><MapPin :size="14" />地点</span>
                <strong>{{ ticket.locationName || ticket.locationText || '未指定地点' }}</strong>
              </div>
              <div class="fact-item">
                <span><UserRound :size="14" />报修人</span>
                <strong>{{ ticket.reporterName }}</strong>
              </div>
              <div class="fact-item">
                <span><Wrench :size="14" />负责维修</span>
                <strong :class="{ muted: !ticket.assigneeName }">{{ ticket.assigneeName ? `${ticket.assigneeName} · ${ticket.assigneeTitle || '维修人员'}` : '尚未派单' }}</strong>
              </div>
              <div class="fact-item">
                <span><CalendarClock :size="14" />提交时间</span>
                <strong>{{ formatFullTime(ticket.createdAt) }}</strong>
              </div>
            </div>
          </section>

          <!-- v1.1 回声聚合：主工单下已并入的重复报修 -->
          <section v-if="ticket.mergedTickets && ticket.mergedTickets.length" class="panel detail-card echo-cluster-card">
            <div class="card-section-head">
              <div class="section-kicker"><Layers :size="17" :stroke-width="1.8" />回声聚合<span class="count-chip">{{ ticket.mergedTickets.length }}</span></div>
              <span class="section-hint">同地点、同类别的重复报修已并入本单</span>
            </div>
            <div class="echo-cluster-intro">
              <div class="echo-ripple" aria-hidden="true"><i></i><i></i><i></i></div>
              <p>这条主工单收到了 <strong>{{ ticket.mergedTickets.length }}</strong> 条重复回声。相关报修人的描述与原声已聚合在此，处理与验收只需跟进一张主工单。</p>
            </div>
            <article v-for="child in ticket.mergedTickets" :key="child.id" class="echo-child">
              <div class="echo-child-head">
                <span class="echo-child-no">{{ child.ticketNo }}</span>
                <span class="echo-child-person"><UserRound :size="13" />{{ child.reporterName }}</span>
                <span class="echo-child-time">{{ formatDateTime(child.createdAt) }} 提交</span>
              </div>
              <p class="echo-child-desc">{{ child.description }}</p>
              <div class="echo-child-foot">
                <span v-if="child.source === 'VOICE'" class="echo-source"><AudioLines :size="13" />附报修原声，已并入下方语音记录</span>
                <span v-else class="echo-source">文字回声</span>
                <router-link v-if="isDispatcher" :to="`/tickets/${child.id}`" class="echo-trace-link">查看并单留痕 <ArrowRight :size="13" /></router-link>
              </div>
            </article>
          </section>

          <!-- v1.2 共鸣回声：没有新建票，却让“不止一个人在等”被看见 -->
          <section v-if="ticket.resonances && ticket.resonances.length" class="panel detail-card resonance-echo-card">
            <div class="card-section-head">
              <div class="section-kicker rose"><RadioTower :size="17" :stroke-width="1.8" />共鸣回声<span class="count-chip">{{ ticket.resonances.length }}</span></div>
              <span class="section-hint">他们用一句话或一段原声说「我也遇到了」</span>
            </div>
            <div class="resonance-echo-intro">
              <div class="resonance-wave-icon" aria-hidden="true"><i></i><i></i><RadioTower :size="18" /></div>
              <p>除了工单与并单，这里还收到了 <strong>{{ ticket.resonances.length }}</strong> 声共鸣。它们没有新建重复票，却让调度员和维修师傅知道：这件事，不止一个人在等。</p>
            </div>
            <div class="resonance-item-list">
              <article v-for="item in ticket.resonances" :key="item.id" class="resonance-item">
                <div class="resonance-avatar">{{ initials(item.reporterName) }}</div>
                <div class="resonance-item-body">
                  <div class="resonance-item-head">
                    <strong>{{ item.reporterName }}</strong>
                    <span>{{ item.reporterTitle || '报修人' }}</span>
                    <time>{{ formatDateTime(item.createdAt) }}</time>
                  </div>
                  <p class="resonance-item-note"><Quote :size="13" />{{ item.note }}</p>
                  <div v-if="item.voiceId" class="resonance-voice-proof">
                    <span><AudioLines :size="13" />附带本人报修原声</span>
                    <span v-if="item.voiceDurationMs">{{ formatDurationMs(item.voiceDurationMs) }}</span>
                    <span>已汇入下方“现场语音”，可直接回放</span>
                  </div>
                </div>
              </article>
            </div>
          </section>

          <!-- v1.3 修复回声签：只由已闭环工单真实记录生成的纪念凭证 -->
          <EchoPostcard v-if="ticket.status === 'CLOSED'" :ticket="ticket" />
          <EchoRecheck v-if="ticket.status === 'CLOSED'" :ticket="ticket" @updated="loadTicket(true)" />

          <!-- 智能整理记录 -->
          <section v-if="ticket.aiSignals || ticket.aiConfidence !== null" class="panel detail-card ai-record-card">
            <div class="ai-head">
              <div>
                <div class="section-kicker amber"><Sparkles :size="17" :stroke-width="1.8" />智能整理记录</div>
                <p class="ai-sub">提交时的辅助判断，报修内容以报修人确认后的版本为准。</p>
              </div>
              <div v-if="ticket.aiConfidence !== null" class="confidence-pill">
                <span>信息完整度</span><strong>{{ ticket.aiConfidence }}%</strong>
              </div>
            </div>
            <div v-if="ticket.aiConfidence !== null" class="confidence-bar"><span :style="{ width: `${ticket.aiConfidence}%` }"></span></div>
            <ul v-if="signalsList.length" class="reason-list">
              <li v-for="signal in signalsList" :key="signal"><span class="reason-mark"></span>{{ signal }}</li>
            </ul>
            <p class="ai-source">来源：{{ ticket.source === 'VOICE' ? '语音报修 · 语音转写后由规则分诊整理' : '文字报修 · 规则分诊整理' }}。完整度只反映线索是否齐全，不代表模型准确率。</p>
          </section>

          <!-- v1.1 历史回声：同类别已闭环案例 -->
          <section v-if="canShowHistory" class="panel detail-card history-echo-card">
            <div class="card-section-head">
              <div class="section-kicker green"><BookOpen :size="17" :stroke-width="1.8" />历史回声<span class="count-chip" v-if="!similarCasesLoading">{{ similarCases.length }}</span></div>
              <span class="section-hint">同类别已闭环工单的真实处置记录，供现场参考</span>
            </div>
            <div v-if="similarCasesLoading" class="history-loading">
              <div v-for="n in 2" :key="n" class="history-skeleton"><div class="skeleton" style="width: 30%; height: 14px;"></div><div class="skeleton" style="width: 82%; height: 12px; margin-top: 10px;"></div></div>
            </div>
            <div v-else-if="similarCasesError" class="form-error"><CircleAlert :size="15" /><span>{{ similarCasesError }}</span><button class="link-inline" type="button" @click="loadSimilarCases">重试</button></div>
            <div v-else class="case-list">
              <article v-for="item in similarCases" :key="item.id" class="case-item">
                <div class="case-top">
                  <div class="case-id-line">
                    <span class="case-no">{{ item.ticketNo }}</span>
                    <span v-if="item.sameLocation" class="same-place-tag"><MapPin :size="12" />同地点案例</span>
                  </div>
                  <span class="case-date">{{ formatDateTime(item.closedAt) }} 闭环</span>
                </div>
                <h3>{{ item.title }}</h3>
                <div class="case-resolution">
                  <span class="case-resolution-label">处置回声</span>
                  <p>{{ item.resolutionNote || '该工单已完成维修并通过验收，无额外文字说明。' }}</p>
                </div>
                <div class="case-foot">
                  <span>维修用时 {{ formatMinutes(item.resolveMinutes) }}</span>
                  <span class="case-stars"><Star :size="12" fill="currentColor" />{{ item.satisfaction }} 星评价</span>
                </div>
              </article>
            </div>
          </section>

          <!-- 语音记录 -->
          <section v-if="ticket.voices && ticket.voices.length" class="panel detail-card voice-record-card">
            <div class="card-section-head">
              <div class="section-kicker"><AudioLines :size="17" :stroke-width="1.8" />现场语音<span class="count-chip">{{ ticket.voices.length }}</span></div>
              <span class="section-hint">保留原声，可回放核对</span>
            </div>
            <div class="voice-entries">
              <article v-for="voice in ticket.voices" :key="voice.id" class="voice-entry">
                <div class="voice-entry-head">
                  <span class="voice-kind">{{ VOICE_KIND_LABEL[voice.kind] || '语音记录' }}</span>
                  <span>{{ voice.uploaderName }} · {{ formatDateTime(voice.createdAt) }}<template v-if="voice.durationMs"> · {{ formatDurationMs(voice.durationMs) }}</template></span>
                </div>
                <VoicePlayer :voice-id="voice.id" :duration-ms="voice.durationMs" />
                <p class="voice-transcript">“{{ voice.transcript }}”</p>
              </article>
            </div>
          </section>

          <!-- 处理时间线 -->
          <section class="panel detail-card timeline-card">
            <div class="card-section-head">
              <div class="section-kicker"><History :size="17" :stroke-width="1.8" />处理时间线</div>
              <span class="section-hint">共 {{ ticket.events.length }} 条记录</span>
            </div>
            <ol class="timeline">
              <li v-for="event in ticket.events" :key="event.id" class="timeline-item">
                <div class="timeline-node" :class="`node-${EVENT_META[event.eventType]?.tone || 'gray'}`">
                  <component :is="eventIcon(event.eventType)" :size="15" :stroke-width="1.9" />
                </div>
                <div class="timeline-content">
                  <div class="timeline-head">
                    <strong>{{ EVENT_META[event.eventType]?.label || event.eventType }}</strong>
                    <span class="timeline-actor">{{ event.actorName || '系统' }}</span>
                    <span class="timeline-time">{{ formatFullTime(event.createdAt) }}</span>
                  </div>
                  <p>{{ event.content }}</p>
                </div>
              </li>
            </ol>

            <div v-if="canComment" class="comment-composer">
              <label class="field-label" for="comment-input">补充备注</label>
              <textarea
                id="comment-input"
                v-model="commentText"
                class="textarea"
                rows="2"
                maxlength="1000"
                :placeholder="isDispatcher ? '给报修人或维修人员留一条调度备注…' : '可以补充现场情况，或回复处理进展…'"
              ></textarea>
              <div class="comment-foot">
                <span v-if="commentError" class="inline-error">{{ commentError }}</span>
                <span v-else class="comment-hint">备注会出现在时间线里，与此工单相关的人都能看到。</span>
                <button class="btn btn-secondary btn-sm" type="button" :disabled="addingComment || !commentText.trim()" @click="submitComment">
                  <LoaderCircle v-if="addingComment" :size="14" class="spin" /><Send v-else :size="14" />{{ addingComment ? '提交中' : '添加备注' }}
                </button>
              </div>
            </div>
          </section>
        </div>

        <aside class="detail-side">
          <!-- 当前进度 -->
          <section class="panel status-card">
            <div class="status-card-top">
              <span class="aside-overline">当前进度</span>
              <StatusBadge :status="ticket.status" />
            </div>
            <p class="status-sentence">{{ statusHint }}</p>
            <ol v-if="ticket.status !== 'MERGED'" class="stage-steps" aria-label="工单处理步骤">
              <li
                v-for="(step, index) in stageSteps"
                :key="step"
                :class="{ done: index < stageIndex || ticket.status === 'CLOSED', current: index === stageIndex && ticket.status !== 'CLOSED' }"
              >
                <span class="stage-dot"><Check v-if="index < stageIndex || ticket.status === 'CLOSED'" :size="10" :stroke-width="3" /></span>
                <span class="stage-label">{{ step }}</span>
              </li>
            </ol>
            <div v-if="ticket.status === 'MERGED'" class="merged-summary">
              <Layers :size="19" :stroke-width="1.8" />
              <div>
                <p>重复报修已聚合到主工单 <router-link :to="mergedParentPath" class="merged-parent-link">{{ ticket.mergedIntoNo }}</router-link></p>
                <span>本单只保留并单留痕，后续进度与验收请以主工单为准。</span>
              </div>
            </div>
            <div v-if="ticket.status === 'CLOSED'" class="closed-summary">
              <div class="closed-stars">
                <Star v-for="n in 5" :key="n" :size="14" :fill="n <= ticket.satisfaction ? 'currentColor' : 'none'" :stroke-width="1.7" />
                <span>{{ ticket.satisfaction }} 星验收</span>
              </div>
              <p v-if="ticket.feedback">“{{ ticket.feedback }}”</p>
            </div>
          </section>

          <!-- v1.1 调度员：回声聚合建议（把新重复票并入较早的主工单） -->
          <section v-if="isDispatcher && ticket.status === 'PENDING_DISPATCH' && (mergeLoading || mergeCandidates.length || mergeError)" class="panel action-card merge-card">
            <div class="action-head">
              <div class="action-icon amber"><Layers :size="19" :stroke-width="1.8" /></div>
              <div>
                <h2>回声聚合建议</h2>
                <p>发现更早创建、同地点同类别的报修。并入主工单，只跟进一次。</p>
              </div>
            </div>
            <div v-if="mergeLoading" class="merge-loading">
              <div class="skeleton" style="width: 34%; height: 13px;"></div>
              <div class="skeleton" style="width: 84%; height: 14px; margin-top: 10px;"></div>
              <div class="skeleton" style="width: 100%; height: 34px; margin-top: 12px;"></div>
            </div>
            <ul v-else-if="mergeCandidates.length" class="merge-list">
              <li v-for="candidate in mergeCandidates" :key="candidate.id" class="merge-candidate">
                <div class="merge-top">
                  <span class="merge-no">{{ candidate.ticketNo }}</span>
                  <StatusBadge :status="candidate.status" />
                </div>
                <h3>{{ candidate.title }}</h3>
                <p class="merge-desc">{{ candidate.description }}</p>
                <div class="merge-meta">
                  <span><UserRound :size="13" />{{ candidate.reporterName }}</span>
                  <span>{{ relativeTime(candidate.createdAt) }}提交</span>
                  <span v-if="candidate.echoCount > 0" class="merge-echo-count">已聚合 {{ candidate.echoCount }} 条回声</span>
                  <span v-if="candidate.resonanceCount > 0" class="merge-resonance-count">已有 {{ candidate.resonanceCount }} 声共鸣</span>
                </div>
                <button type="button" class="btn btn-accent btn-sm merge-btn" :disabled="Boolean(mergingTargetId)" @click="mergeIntoCandidate(candidate)">
                  <LoaderCircle v-if="mergingTargetId === candidate.id" :size="15" class="spin" />
                  <Merge v-else :size="15" />
                  {{ mergingTargetId === candidate.id ? '正在聚合回声…' : '并到这张主工单' }}
                </button>
              </li>
            </ul>
            <p v-if="mergeError" class="form-error"><CircleAlert :size="15" /><span>{{ mergeError }}</span><button class="link-inline" type="button" @click="loadMergeCandidates">重试</button></p>
            <p v-if="mergeCandidates.length" class="merge-explain">并单后，本单标记为“已并单”；描述与原声并入主工单，紧急程度与安全风险取较高值，主工单获得一枚“回声”。</p>
          </section>

          <!-- 调度员：派单建议 -->
          <section v-if="isDispatcher" class="panel action-card dispatch-card">
            <template v-if="canSuggest">
              <div class="action-head">
                <div class="action-icon green"><Send :size="19" :stroke-width="1.8" /></div>
                <div>
                  <h2>{{ ticket.status === 'PROCESSING' ? '改派或确认负责人' : '派单建议' }}</h2>
                  <p>按技能匹配、在办量和高危任务综合计算。</p>
                </div>
              </div>

              <label class="field dispatch-note-field">
                <span class="field-label">派单备注 <small>选填</small></span>
                <input v-model="dispatchNote" class="input" type="text" maxlength="500" placeholder="例如：积水路滑，请带防滑提示牌" :disabled="Boolean(actionLoading)" />
              </label>

              <div v-if="suggestionsLoading" class="suggestion-loading">
                <div v-for="n in 3" :key="n" class="suggestion-skeleton">
                  <div class="skeleton" style="width: 36px; height: 36px; border-radius: 10px;"></div>
                  <div class="skel-lines"><div class="skeleton" style="width: 42%; height: 14px;"></div><div class="skeleton" style="width: 75%; height: 11px;"></div></div>
                </div>
              </div>
              <div v-else-if="suggestionsError" class="form-error suggestions-error">
                <CircleAlert :size="16" /><span>{{ suggestionsError }}</span>
                <button class="link-inline" type="button" @click="loadSuggestions">重试</button>
              </div>
              <template v-else>
                <ul class="suggestion-list">
                  <li
                    v-for="(item, index) in suggestions"
                    :key="item.technicianId"
                    class="suggestion-item"
                    :class="{ chosen: ticket.assigneeId === item.technicianId, recommended: index === 0 }"
                  >
                    <div class="suggestion-top">
                      <div class="suggestion-person">
                        <div class="tech-avatar">{{ initials(item.displayName) }}</div>
                        <div class="tech-copy">
                          <div class="tech-name-line">
                            <strong>{{ item.displayName }}</strong>
                            <span class="score-chip">{{ item.score }} 分</span>
                            <span v-if="index === 0 && ticket.assigneeId !== item.technicianId" class="recommend-chip">建议首选</span>
                            <span v-if="ticket.assigneeId === item.technicianId" class="current-chip">当前负责人</span>
                          </div>
                          <span class="tech-title">{{ item.title }}</span>
                        </div>
                      </div>
                      <div class="tech-capacity"><strong>{{ item.activeCount }}</strong><small>在办</small></div>
                    </div>
                    <div class="tech-skills">
                      <span v-for="skill in item.skills" :key="skill" :class="{ matched: skill === ticket.categoryRequiredSkill }">{{ skill }}</span>
                    </div>
                    <ul class="tech-reasons">
                      <li v-for="reason in item.reasons" :key="reason">{{ reason }}</li>
                    </ul>
                    <button
                      type="button"
                      class="btn btn-sm assign-btn"
                      :class="ticket.assigneeId === item.technicianId ? 'btn-secondary' : 'btn-primary'"
                      :disabled="ticket.assigneeId === item.technicianId || Boolean(actionLoading)"
                      @click="assignTo(item)"
                    >
                      <LoaderCircle v-if="actionLoading === `assign-${item.technicianId}`" :size="14" class="spin" />
                      {{ actionLoading === `assign-${item.technicianId}` ? '正在派单…' : ticket.assigneeId === item.technicianId ? '当前处理人' : ticket.assigneeId ? '改派给 TA' : '派给 TA' }}
                      <ArrowRight v-if="ticket.assigneeId !== item.technicianId && actionLoading !== `assign-${item.technicianId}`" :size="14" />
                    </button>
                  </li>
                </ul>
                <p class="score-explain">规则评分满分 100：技能匹配 40 分基础＋50 分加成，空闲或低负载可获少量加分，在办和高危任务会扣分。仅供调度员参考，最终由人决定。</p>
              </template>
              <p v-if="dispatchError" class="form-error"><CircleAlert :size="15" />{{ dispatchError }}</p>
            </template>
            <template v-else-if="ticket.status === 'MERGED'">
              <div class="action-head">
                <div class="action-icon amber"><Layers :size="19" :stroke-width="1.8" /></div>
                <div>
                  <h2>重复报修已并入主工单</h2>
                  <p>已聚合到 {{ ticket.mergedIntoNo }}，本单不再单独派单或验收。</p>
                </div>
              </div>
              <router-link :to="mergedParentPath" class="btn btn-primary full-btn">
                打开主工单继续处理 <ArrowRight :size="17" />
              </router-link>
              <div class="outcome-facts">
                <div><span>并入主工单</span><strong>{{ ticket.mergedIntoNo }}</strong></div>
                <div><span>并单时间</span><strong>{{ formatFullTime(ticket.mergedAt) }}</strong></div>
              </div>
            </template>
            <template v-else>
              <div class="action-head">
                <div class="action-icon green"><CheckCircle2 :size="19" :stroke-width="1.8" /></div>
                <div>
                  <h2>{{ ticket.status === 'PENDING_ACCEPTANCE' ? '已派单，等待验收' : '工单已闭环' }}</h2>
                  <p>{{ ticket.status === 'PENDING_ACCEPTANCE' ? `${ticket.assigneeName} 已提交完成，等待 ${ticket.reporterName} 确认结果。` : '这张工单已经完成维修并通过验收，无需继续调度。' }}</p>
                </div>
              </div>
              <div class="outcome-facts">
                <div><span>负责维修</span><strong>{{ ticket.assigneeName || '—' }}</strong></div>
                <div><span>{{ ticket.status === 'CLOSED' ? '验收时间' : '完成时间' }}</span><strong>{{ formatFullTime(ticket.status === 'CLOSED' ? ticket.closedAt : ticket.resolvedAt) }}</strong></div>
                <div v-if="ticket.assignedAt"><span>响应处理</span><strong>{{ formatMinutes((new Date(ticket.assignedAt) - new Date(ticket.createdAt)) / 60000) }}</strong></div>
                <div v-if="ticket.status === 'CLOSED'"><span>处理总用时</span><strong>{{ formatMinutes((new Date(ticket.closedAt) - new Date(ticket.createdAt)) / 60000) }}</strong></div>
              </div>
            </template>
          </section>

          <!-- 报修人：待验收 -->
          <section v-if="isOwnerReporter && ticket.status === 'PENDING_ACCEPTANCE'" class="panel action-card accept-card">
            <div class="action-head">
              <div class="action-icon amber"><BadgeCheck :size="20" :stroke-width="1.8" /></div>
              <div>
                <h2>维修已完成，请验收</h2>
                <p>{{ ticket.assigneeName }} 已提交完成，请确认现场是否修好。</p>
              </div>
            </div>
            <div class="rating-area">
              <span class="rating-question">这次维修你满意吗？</span>
              <div class="star-picker" role="radiogroup" aria-label="满意度评分" @mouseleave="hoverRating = 0">
                <button
                  v-for="n in 5"
                  :key="n"
                  type="button"
                  role="radio"
                  :aria-label="`${n} 星`"
                  :aria-checked="rating === n"
                  :class="{ filled: n <= (hoverRating || rating) }"
                  @mouseenter="hoverRating = n"
                  @focus="hoverRating = n"
                  @blur="hoverRating = 0"
                  @click="rating = n; acceptError = ''"
                >
                  <Star :size="28" :stroke-width="1.55" :fill="n <= (hoverRating || rating) ? 'currentColor' : 'none'" />
                </button>
                <span class="rating-word">{{ ratingHint }}</span>
              </div>
            </div>
            <label class="field">
              <span class="field-label">验收评价 <small>选填</small></span>
              <textarea v-model="feedback" class="textarea" rows="3" maxlength="500" placeholder="说说维修结果，或者给师傅留句话…"></textarea>
            </label>
            <p v-if="acceptError" class="form-error"><CircleAlert :size="15" />{{ acceptError }}</p>
            <button type="button" class="btn btn-primary btn-lg full-btn" :disabled="accepting" @click="acceptTicket">
              <LoaderCircle v-if="accepting" :size="18" class="spin" /><CheckCircle2 v-else :size="18" />
              {{ accepting ? '正在提交验收…' : '确认验收并闭环' }}
            </button>
            <button type="button" class="reopen-link" @click="showReopen = !showReopen">
              <RotateCcw :size="14" />问题还没解决？申请返工
            </button>
            <div v-if="showReopen" class="reopen-box">
              <label class="field">
                <span class="field-label">返工原因</span>
                <textarea v-model="reopenReason" class="textarea" rows="3" maxlength="500" placeholder="例如：门锁仍然卡顿，问题没有完全解决。"></textarea>
              </label>
              <p v-if="reopenError" class="form-error"><CircleAlert :size="15" />{{ reopenError }}</p>
              <div class="reopen-actions">
                <button type="button" class="btn btn-secondary btn-sm" @click="showReopen = false">暂不返工</button>
                <button type="button" class="btn btn-primary btn-sm" :disabled="reopening" @click="reopenTicket">
                  <LoaderCircle v-if="reopening" :size="14" class="spin" />提交返工申请
                </button>
              </div>
            </div>
          </section>

          <section v-else-if="isReporter && ticket.status === 'CLOSED'" class="panel action-card closed-feedback-card">
            <div class="finished-mark"><CheckCircle2 :size="27" :stroke-width="1.7" /></div>
            <h2>这张工单已闭环</h2>
            <p class="finished-desc">感谢你的反馈，每一次报修都让校园更好用一点。</p>
            <div class="accepted-rating">
              <strong>{{ ticket.satisfaction }}<small> / 5 星</small></strong>
              <div class="stars-static"><Star v-for="n in 5" :key="n" :size="15" :fill="n <= ticket.satisfaction ? 'currentColor' : 'none'" :stroke-width="1.7" /></div>
            </div>
            <blockquote v-if="ticket.feedback">“{{ ticket.feedback }}”</blockquote>
            <div class="timeline-mini">
              <div><span>提交</span><strong>{{ formatDateTime(ticket.createdAt) }}</strong></div>
              <div><span>完成维修</span><strong>{{ formatDateTime(ticket.resolvedAt) }}</strong></div>
              <div><span>验收闭环</span><strong>{{ formatDateTime(ticket.closedAt) }}</strong></div>
            </div>
          </section>

          <section v-else-if="isReporter && ticket.status === 'MERGED'" class="panel action-card merged-feedback-card">
            <div class="finished-mark taupe"><Layers :size="27" :stroke-width="1.7" /></div>
            <h2>这条报修已并入主工单</h2>
            <p class="finished-desc">调度员判定它与更早的同类报修重复。你的描述已经聚合，原声也已并入主工单统一处理。</p>
            <router-link :to="mergedParentPath" class="btn btn-primary full-btn merged-parent-btn">
              查看主工单 {{ ticket.mergedIntoNo }} <ArrowRight :size="16" />
            </router-link>
            <div class="waiting-facts">
              <div><span>并入主工单</span><strong>{{ ticket.mergedIntoNo }}</strong></div>
              <div><span>并单时间</span><strong>{{ formatDateTime(ticket.mergedAt) }}</strong></div>
            </div>
          </section>

          <section v-else-if="isReporter && !isOwnerReporter && myResonance" class="panel action-card resonance-follow-card">
            <div class="finished-mark rose"><RadioTower :size="27" :stroke-width="1.7" /></div>
            <h2>你的共鸣，已经在这里被看见</h2>
            <p class="finished-desc">你没有新建重复工单，但你的补充{{ myResonance.voiceId ? '和报修原声' : '' }}已经汇入这张主工单。当前由 {{ ticket.assigneeName || '调度员' }} 继续跟进，这份关切会被一并回应。</p>
            <blockquote class="my-resonance-quote"><Quote :size="15" />“{{ myResonance.note }}”</blockquote>
            <div class="waiting-facts">
              <div><span>我的共鸣</span><strong>第 {{ ticket.resonances.findIndex((item) => item.reporterId === auth.user?.id) + 1 }} 声</strong></div>
              <div><span>包含原声</span><strong>{{ myResonance.voiceId ? '已汇入，可回放' : '一句话作证' }}</strong></div>
            </div>
          </section>

          <section v-else-if="isReporter" class="panel action-card waiting-card">
            <div class="waiting-icon">
              <Inbox v-if="ticket.status === 'PENDING_DISPATCH'" :size="24" :stroke-width="1.65" />
              <Wrench v-else :size="24" :stroke-width="1.65" />
            </div>
            <h2>{{ ticket.status === 'PENDING_DISPATCH' ? '已收到，等待调度员派单' : '维修人员正在处理' }}</h2>
            <p v-if="ticket.status === 'PENDING_DISPATCH'">调度员看到后会安排合适的维修人员。处理进展会出现在左侧时间线中。</p>
            <p v-else>{{ ticket.assigneeName }} 已接单。完成维修并提交后，这里会出现“去验收”的入口。</p>
            <div class="waiting-facts">
              <div><span>提交时间</span><strong>{{ formatDateTime(ticket.createdAt) }}</strong></div>
              <div><span>负责维修</span><strong>{{ ticket.assigneeName || '等待分配' }}</strong></div>
            </div>
          </section>

          <!-- 维修人员：处理操作 -->
          <template v-if="isTechnician && isAssignedTech">
            <section v-if="ticket.status === 'PROCESSING'" class="panel action-card progress-card">
              <div class="action-head">
                <div class="action-icon green"><Hammer :size="19" :stroke-width="1.8" /></div>
                <div>
                  <h2>更新处理进展</h2>
                  <p>让调度员和报修人看到现场情况。</p>
                </div>
              </div>
              <div class="progress-tabs" role="tablist" aria-label="进展记录方式">
                <button type="button" role="tab" :class="{ active: progressMode === 'text' }" :aria-selected="progressMode === 'text'" :disabled="progressUploading || progressRecording" @click="changeProgressMode('text')">
                  <PenLine :size="15" />文字说明
                </button>
                <button type="button" role="tab" :class="{ active: progressMode === 'voice' }" :aria-selected="progressMode === 'voice'" :disabled="progressUploading || progressRecording" @click="changeProgressMode('voice')">
                  <AudioLines :size="15" />语音记录
                </button>
              </div>

              <template v-if="progressMode === 'text'">
                <textarea v-model="progressText" class="textarea" rows="4" maxlength="1000" placeholder="例如：已到现场检查，判断为水管接头老化，正在更换。"></textarea>
                <button type="button" class="btn btn-primary full-btn" :disabled="progressSubmitting || !progressText.trim()" @click="submitProgressText">
                  <LoaderCircle v-if="progressSubmitting" :size="17" class="spin" /><Send v-else :size="16" />{{ progressSubmitting ? '正在记录…' : '记入处理时间线' }}
                </button>
              </template>

              <template v-else>
                <div v-if="pendingProgressVoice" class="pending-voice">
                  <div class="pending-title"><CheckCircle2 :size="16" />语音已转写，请确认内容</div>
                  <VoicePlayer :voice-id="pendingProgressVoice.voiceId" :duration-ms="pendingProgressVoice.durationMs" compact />
                  <blockquote>{{ pendingProgressVoice.transcript }}</blockquote>
                  <div class="pending-actions">
                    <button type="button" class="btn btn-primary btn-sm" :disabled="progressSubmitting" @click="submitProgressVoice">
                      <LoaderCircle v-if="progressSubmitting" :size="14" class="spin" /><Check v-else :size="15" />确认记入时间线
                    </button>
                    <button type="button" class="btn btn-ghost btn-sm" :disabled="progressSubmitting" @click="discardPendingVoice"><X :size="14" />丢弃重录</button>
                  </div>
                </div>
                <div v-else class="voice-progress-input">
                  <button type="button" class="btn btn-secondary full-btn" :class="{ 'btn-danger': progressRecording }" :disabled="progressUploading" @click="toggleProgressRecording">
                    <Square v-if="progressRecording" :size="16" fill="currentColor" /><Mic v-else :size="17" />
                    {{ progressRecording ? `停止录音 ${formatTimer(progressSeconds)}` : progressUploading ? '正在转写语音…' : '录一段现场进展' }}
                  </button>
                  <input ref="progressFileInput" type="file" class="visually-hidden" accept="audio/wav,audio/mpeg,audio/mp4,audio/webm,audio/ogg,audio/flac,audio/aac,.wav,.mp3,.m4a,.webm,.ogg,.flac,.aac" @change="onProgressFile" />
                  <button type="button" class="btn btn-ghost btn-sm upload-progress-btn" :disabled="progressUploading || progressRecording" @click="progressFileInput?.click()">
                    <Upload :size="15" />上传已有录音
                  </button>
                  <p class="voice-progress-hint">录音会先转成文字，由你确认后再写入时间线；上传格式支持 WAV、MP3、M4A、WebM、OGG。</p>
                </div>
              </template>
              <p v-if="progressError || progressRecorderError" class="form-error"><CircleAlert :size="15" />{{ progressError || progressRecorderError }}</p>
            </section>

            <section v-if="ticket.status === 'PROCESSING'" class="panel action-card resolve-card">
              <div class="action-head">
                <div class="action-icon amber"><BadgeCheck :size="19" :stroke-width="1.8" /></div>
                <div>
                  <h2>现场处理完了吗？</h2>
                  <p>提交后将通知报修人验收。</p>
                </div>
              </div>
              <label class="field">
                <span class="field-label">完成说明 <small>选填</small></span>
                <textarea v-model="resolveNote" class="textarea" rows="2" maxlength="500" placeholder="例如：已更换配件并测试，现场恢复正常。"></textarea>
              </label>
              <p v-if="resolveError" class="form-error"><CircleAlert :size="15" />{{ resolveError }}</p>
              <button type="button" class="btn btn-primary full-btn" :disabled="resolving" @click="resolveTicket">
                <LoaderCircle v-if="resolving" :size="17" class="spin" /><CheckCircle2 v-else :size="17" />
                {{ resolving ? '正在提交…' : '提交完成，请报修人验收' }}
              </button>
            </section>

            <section v-else-if="ticket.status === 'PENDING_ACCEPTANCE'" class="panel action-card tech-done-card">
              <div class="finished-mark amber"><Clock3 :size="26" :stroke-width="1.7" /></div>
              <h2>已提交完成，等待验收</h2>
              <p>{{ ticket.reporterName }} 正在确认维修结果。如果对方申请返工，工单会回到“处理中”。</p>
              <div class="waiting-facts">
                <div><span>提交完成时间</span><strong>{{ formatDateTime(ticket.resolvedAt) }}</strong></div>
                <div><span>当前状态</span><strong>等待 {{ ticket.reporterName }} 验收</strong></div>
              </div>
            </section>

            <section v-else-if="ticket.status === 'CLOSED'" class="panel action-card tech-done-card">
              <div class="finished-mark"><CheckCircle2 :size="27" :stroke-width="1.7" /></div>
              <h2>任务已闭环</h2>
              <p>感谢你的处理，这张工单已经通过验收。</p>
              <div class="accepted-rating">
                <strong>{{ ticket.satisfaction }}<small> / 5 星</small></strong>
                <div class="stars-static"><Star v-for="n in 5" :key="n" :size="15" :fill="n <= ticket.satisfaction ? 'currentColor' : 'none'" :stroke-width="1.7" /></div>
              </div>
              <blockquote v-if="ticket.feedback">“{{ ticket.feedback }}”</blockquote>
              <div class="waiting-facts">
                <div><span>验收时间</span><strong>{{ formatDateTime(ticket.closedAt) }}</strong></div>
                <div><span>处理总用时</span><strong>{{ formatMinutes((new Date(ticket.closedAt) - new Date(ticket.createdAt)) / 60000) }}</strong></div>
              </div>
            </section>
          </template>
        </aside>
      </div>
    </template>
  </div>
</template>

<style scoped>
.detail-page {
  max-width: 1320px;
  padding-top: 24px;
}

.detail-topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 15px;
}

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--muted);
  font-size: 13px;
  font-weight: 600;
  padding: 6px 8px 6px 3px;
  border-radius: 7px;
  transition: color 0.15s, background-color 0.15s;
}

.back-link:hover {
  color: var(--green-deep);
  background: rgba(23, 63, 53, 0.055);
}

.refresh-btn {
  color: var(--muted);
  font-size: 12px;
}

.detail-header {
  margin-bottom: 23px;
}

.detail-label-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 11px;
  margin-bottom: 11px;
}

.ticket-code {
  font-family: "SFMono-Regular", Consolas, "Liberation Mono", monospace;
  font-size: 12px;
  color: var(--muted);
  padding: 3px 7px;
  background: rgba(255, 253, 248, 0.65);
  border: 1px solid var(--line);
  border-radius: 6px;
}

.category-tag {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--green);
}

.safety-tag,
.source-tag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 6px;
  border-radius: 5px;
  font-size: 11px;
  font-weight: 650;
  line-height: 1.5;
}

.safety-tag {
  color: var(--red-deep);
  background: var(--red-soft);
  border: 1px solid #efc9bc;
}

.source-tag {
  color: var(--green);
  background: var(--green-soft);
  border: 1px solid #cfe2d9;
}

.detail-header h1 {
  font-family: var(--font-serif);
  font-size: clamp(28px, 3.6vw, 42px);
  font-weight: 700;
  line-height: 1.35;
  letter-spacing: -0.02em;
  color: var(--ink);
  max-width: 1020px;
  text-wrap: balance;
}

.detail-meta-line {
  display: flex;
  flex-wrap: wrap;
  gap: 7px 22px;
  margin-top: 13px;
  color: var(--muted);
  font-size: 12.5px;
}

.detail-meta-line span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.detail-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 355px;
  gap: 22px;
  align-items: start;
}

.detail-main {
  display: flex;
  flex-direction: column;
  gap: 17px;
  min-width: 0;
}

.detail-side {
  display: flex;
  flex-direction: column;
  gap: 15px;
  position: sticky;
  top: 20px;
}

.detail-card {
  padding: 22px 25px 23px;
}

.card-section-head,
.ai-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 15px;
  margin-bottom: 15px;
}

.section-kicker {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-family: var(--font-serif);
  font-size: 18px;
  font-weight: 700;
  color: var(--ink);
  line-height: 1.4;
}

.section-kicker svg {
  color: var(--green);
}

.section-kicker.amber svg {
  color: var(--amber-deep);
}

.section-hint {
  color: var(--muted-light);
  font-size: 11.5px;
  padding-top: 4px;
  white-space: nowrap;
}

.count-chip {
  display: inline-grid;
  place-items: center;
  min-width: 20px;
  height: 20px;
  border-radius: 6px;
  background: var(--green-soft);
  color: var(--green);
  font-family: var(--font-sans);
  font-size: 11px;
  font-weight: 650;
}

.description-text {
  font-family: var(--font-serif);
  color: #2c3d37;
  font-size: 17px;
  font-weight: 600;
  line-height: 1.95;
  letter-spacing: 0.005em;
  padding-left: 15px;
  border-left: 3px solid #dcb16e;
}

.fact-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 1px;
  background: var(--line);
  border: 1px solid var(--line);
  border-radius: 11px;
  margin-top: 22px;
  overflow: hidden;
}

.fact-item {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 11px 13px;
  background: #fbf8f1;
  min-width: 0;
}

.fact-item span {
  display: flex;
  align-items: center;
  gap: 5px;
  color: var(--muted-light);
  font-size: 11px;
}

.fact-item strong {
  color: var(--ink-soft);
  font-size: 13px;
  font-weight: 600;
  line-height: 1.6;
  overflow-wrap: anywhere;
}

.fact-item strong.muted {
  color: var(--muted);
  font-weight: 500;
}

.ai-record-card {
  background: #fcf8ef;
  border-color: #e9dcc4;
  box-shadow: none;
}

.ai-sub {
  margin-top: 3px;
  color: var(--muted);
  font-size: 12px;
  line-height: 1.7;
}

.confidence-pill {
  flex-shrink: 0;
  display: flex;
  align-items: baseline;
  gap: 4px;
  padding: 6px 10px;
  border-radius: 9px;
  background: var(--green-soft);
  border: 1px solid #cde0d5;
  color: var(--green);
  font-size: 11px;
  white-space: nowrap;
}

.confidence-pill strong {
  font-size: 17px;
  line-height: 1;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.confidence-bar {
  height: 5px;
  border-radius: 5px;
  background: #e8dcc6;
  overflow: hidden;
  margin-bottom: 13px;
}

.confidence-bar span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: var(--green-bright);
}

.reason-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.reason-list li {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  color: #44564f;
  font-size: 12.5px;
  line-height: 1.7;
}

.reason-mark {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #839e91;
  margin-top: 8px;
  flex-shrink: 0;
}

.ai-source {
  margin-top: 13px;
  padding-top: 10px;
  border-top: 1px dashed #e2d4bd;
  color: var(--muted-light);
  font-size: 11px;
  line-height: 1.65;
}

.voice-entries {
  display: flex;
  flex-direction: column;
  gap: 13px;
}

.voice-entry {
  padding: 13px 14px 12px;
  border-radius: 12px;
  background: #fbf8f1;
  border: 1px solid #ebe1cf;
}

.voice-entry-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px 9px;
  margin-bottom: 9px;
  color: var(--muted-light);
  font-size: 11.5px;
}

.voice-kind {
  color: var(--amber-deep);
  font-weight: 650;
  font-size: 12px;
}

.voice-transcript {
  margin-top: 10px;
  padding-left: 11px;
  border-left: 2px solid #d9be8d;
  font-family: var(--font-serif);
  color: #3f524b;
  font-size: 14px;
  line-height: 1.85;
  font-weight: 600;
}

.timeline {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 0;
  margin-left: 3px;
}

.timeline-item {
  position: relative;
  display: flex;
  gap: 13px;
  padding-bottom: 20px;
}

.timeline-item:last-child {
  padding-bottom: 3px;
}

.timeline-item::before {
  content: "";
  position: absolute;
  left: 14px;
  top: 30px;
  bottom: -4px;
  width: 1px;
  background: #e8dfcf;
}

.timeline-item:last-child::before {
  display: none;
}

.timeline-node {
  position: relative;
  z-index: 1;
  flex-shrink: 0;
  width: 30px;
  height: 30px;
  border-radius: 9px;
  display: grid;
  place-items: center;
  border: 1px solid transparent;
}

.node-ink { background: #ede9df; color: #4e5d56; border-color: #dfd9cb; }
.node-amber { background: var(--amber-soft); color: var(--amber-deep); border-color: #edd5a9; }
.node-teal { background: var(--green-soft); color: var(--green); border-color: #cee1d7; }
.node-green { background: #e2f0e9; color: var(--green-deep); border-color: #c7ddd1; }
.node-red { background: var(--red-soft); color: var(--red-deep); border-color: #edc8bb; }
.node-gray { background: #f0ede7; color: #69736d; border-color: #e0d9cc; }

.timeline-content {
  flex: 1;
  min-width: 0;
  padding-top: 1px;
}

.timeline-head {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 4px 8px;
}

.timeline-head strong {
  font-size: 13.5px;
  font-weight: 680;
  color: var(--ink);
}

.timeline-actor {
  font-size: 11.5px;
  color: var(--muted);
}

.timeline-time {
  font-size: 11px;
  color: var(--muted-light);
  margin-left: auto;
  white-space: nowrap;
}

.timeline-content p {
  margin-top: 5px;
  color: #475953;
  font-size: 13px;
  line-height: 1.8;
  overflow-wrap: anywhere;
}

.comment-composer {
  margin-top: 18px;
  padding-top: 17px;
  border-top: 1px solid var(--line);
}

.comment-composer .field-label {
  margin-bottom: 7px;
}

.comment-composer .textarea {
  min-height: 74px;
  background: #fffefb;
  font-size: 13px;
}

.comment-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 8px;
}

.comment-hint {
  color: var(--muted-light);
  font-size: 11px;
  line-height: 1.6;
}

.inline-error {
  color: var(--red-deep);
  font-size: 11.5px;
  font-weight: 600;
}

.status-card {
  padding: 18px 18px 17px;
}

.status-card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.aside-overline {
  color: var(--muted);
  font-size: 12px;
  font-weight: 650;
}

.status-sentence {
  margin-top: 7px;
  font-family: var(--font-serif);
  font-size: 17px;
  font-weight: 700;
  line-height: 1.55;
  color: var(--ink);
}

.stage-steps {
  display: flex;
  justify-content: space-between;
  gap: 0;
  margin-top: 18px;
  padding-top: 15px;
  border-top: 1px solid var(--line);
}

.stage-steps li {
  position: relative;
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.stage-steps li:not(:last-child)::after {
  content: "";
  position: absolute;
  top: 9px;
  left: calc(50% + 12px);
  right: calc(-50% + 12px);
  height: 1px;
  background: #ded5c5;
}

.stage-steps li.done:not(:last-child)::after {
  background: #86a99b;
}

.stage-dot {
  position: relative;
  z-index: 1;
  width: 19px;
  height: 19px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: #f1ece2;
  border: 1px solid #d9d0c0;
  color: #fff;
}

.stage-steps li.done .stage-dot {
  background: var(--green-bright);
  border-color: var(--green-bright);
}

.stage-steps li.current .stage-dot {
  background: #fffdf8;
  border: 5px solid var(--amber);
  box-shadow: 0 0 0 3px rgba(216, 138, 55, 0.13);
}

.stage-label {
  font-size: 10.5px;
  color: var(--muted-light);
  white-space: nowrap;
}

.stage-steps li.done .stage-label,
.stage-steps li.current .stage-label {
  color: var(--ink-soft);
  font-weight: 600;
}

.closed-summary {
  margin-top: 14px;
  padding: 11px 12px;
  border-radius: 10px;
  background: #f8f5ec;
  border: 1px solid #ebe2d2;
}

.closed-stars,
.stars-static {
  display: flex;
  align-items: center;
  gap: 2px;
  color: #d88b37;
}

.closed-stars span {
  margin-left: 6px;
  color: var(--ink-soft);
  font-size: 12px;
  font-weight: 650;
}

.closed-summary p,
.closed-feedback-card blockquote,
.tech-done-card blockquote {
  margin-top: 7px;
  color: #53625c;
  font-family: var(--font-serif);
  font-size: 12.5px;
  line-height: 1.8;
  font-weight: 600;
}

.action-card {
  padding: 19px 18px 18px;
}

.action-head {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin-bottom: 15px;
}

.action-icon {
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  display: grid;
  place-items: center;
  border-radius: 10px;
}

.action-icon.green {
  color: var(--green);
  background: var(--green-soft);
  border: 1px solid #d0e2d7;
}

.action-icon.amber {
  color: var(--amber-deep);
  background: var(--amber-soft);
  border: 1px solid #efd9b3;
}

.action-head h2 {
  font-family: var(--font-serif);
  font-size: 19px;
  font-weight: 700;
  line-height: 1.4;
  color: var(--ink);
}

.action-head p {
  margin-top: 3px;
  color: var(--muted);
  font-size: 11.5px;
  line-height: 1.65;
}

.dispatch-note-field {
  margin-bottom: 13px;
}

.dispatch-note-field .input {
  height: 37px;
  font-size: 12.5px;
  border-color: #d8cebc;
  background: #fffefb;
}

.suggestion-list {
  display: flex;
  flex-direction: column;
  gap: 9px;
}

.suggestion-item {
  position: relative;
  padding: 12px 12px 11px;
  border-radius: 11px;
  background: #fbf8f1;
  border: 1px solid #e8decc;
}

.suggestion-item.recommended:not(.chosen) {
  border-color: #d9b881;
  background: #fdf7e9;
  box-shadow: inset 3px 0 0 var(--amber);
}

.suggestion-item.chosen {
  background: #f2f7f3;
  border-color: #bfd6c9;
  box-shadow: inset 3px 0 0 var(--green-bright);
}

.suggestion-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.suggestion-person {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.tech-avatar {
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  display: grid;
  place-items: center;
  border-radius: 10px;
  background: #efe4ce;
  color: var(--green-deep);
  font-family: var(--font-serif);
  font-size: 16px;
  font-weight: 700;
}

.tech-copy {
  display: flex;
  flex-direction: column;
  line-height: 1.45;
  min-width: 0;
}

.tech-name-line {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 6px;
}

.tech-name-line strong {
  font-size: 13.5px;
  font-weight: 680;
  color: var(--ink);
}

.tech-title {
  font-size: 10.5px;
  color: var(--muted);
}

.score-chip,
.recommend-chip,
.current-chip {
  padding: 0 5px;
  border-radius: 4px;
  font-size: 10px;
  line-height: 1.65;
  font-weight: 650;
  white-space: nowrap;
}

.score-chip {
  background: #e9e2d5;
  color: #685b48;
}

.recommend-chip {
  background: #f3ddba;
  color: #8a4e0f;
}

.current-chip {
  background: var(--green-soft);
  color: var(--green);
}

.tech-capacity {
  display: flex;
  align-items: baseline;
  gap: 2px;
  color: var(--muted);
  flex-shrink: 0;
}

.tech-capacity strong {
  font-size: 19px;
  line-height: 1;
  font-weight: 680;
  color: var(--ink-soft);
  font-variant-numeric: tabular-nums;
}

.tech-capacity small {
  font-size: 10px;
}

.tech-skills {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  margin: 9px 0 0 42px;
}

.tech-skills span {
  font-size: 10px;
  padding: 1px 6px;
  border-radius: 5px;
  color: #7a705e;
  background: #f0e9db;
  border: 1px solid #e7dcc8;
}

.tech-skills span.matched {
  color: var(--green);
  background: var(--green-soft);
  border-color: #cddfd4;
  font-weight: 650;
}

.tech-reasons {
  margin: 8px 0 0 42px;
  display: flex;
  flex-direction: column;
  gap: 1px;
}

.tech-reasons li {
  position: relative;
  color: #5b675f;
  font-size: 11px;
  line-height: 1.65;
  padding-left: 8px;
}

.tech-reasons li::before {
  content: "";
  position: absolute;
  left: 0;
  top: 7px;
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: #9a9587;
}

.assign-btn {
  width: 100%;
  margin-top: 10px;
  min-height: 33px;
  font-size: 12px;
}

.score-explain {
  margin-top: 12px;
  color: var(--muted-light);
  font-size: 10.5px;
  line-height: 1.7;
}

.suggestion-loading {
  display: flex;
  flex-direction: column;
  gap: 9px;
}

.suggestion-skeleton {
  display: flex;
  gap: 10px;
  padding: 13px;
  border: 1px solid var(--line);
  border-radius: 11px;
}

.skel-lines {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.suggestions-error {
  flex-wrap: wrap;
  align-items: center;
}

.suggestions-error .link-inline {
  margin-left: auto;
  color: var(--red-deep);
}

.action-card > .form-error {
  margin-top: 11px;
}

.outcome-facts,
.waiting-facts {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px 12px;
  padding-top: 13px;
  border-top: 1px solid var(--line);
}

.outcome-facts > div,
.waiting-facts > div {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.outcome-facts span,
.waiting-facts span {
  font-size: 10.5px;
  color: var(--muted-light);
}

.outcome-facts strong,
.waiting-facts strong {
  font-size: 12px;
  font-weight: 600;
  color: var(--ink-soft);
  line-height: 1.6;
}

.rating-area {
  padding: 2px 0 13px;
}

.rating-question {
  display: block;
  font-size: 13px;
  font-weight: 650;
  color: var(--ink-soft);
  margin-bottom: 5px;
}

.star-picker {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 1px;
}

.star-picker button {
  width: 35px;
  height: 36px;
  display: grid;
  place-items: center;
  color: #cfc5b2;
  border-radius: 7px;
  transition: color 0.12s, background-color 0.12s;
}

.star-picker button:hover,
.star-picker button.filled {
  color: #d98b37;
}

.star-picker button:hover {
  background: var(--amber-soft);
}

.rating-word {
  margin-left: 8px;
  color: var(--amber-deep);
  font-size: 12px;
  font-weight: 650;
}

.accept-card .field {
  margin-bottom: 12px;
}

.accept-card .textarea {
  font-size: 13px;
  min-height: 82px;
  background: #fffefb;
}

.full-btn {
  width: 100%;
  min-height: 43px;
}

.reopen-link {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  width: 100%;
  margin-top: 11px;
  padding: 5px;
  color: var(--muted);
  font-size: 11.5px;
  font-weight: 600;
}

.reopen-link:hover {
  color: var(--red-deep);
}

.reopen-box {
  margin-top: 10px;
  padding: 12px;
  border-radius: 11px;
  background: var(--red-soft);
  border: 1px solid #edc9bc;
}

.reopen-box .textarea {
  min-height: 80px;
  background: #fffdf9;
  font-size: 12.5px;
}

.reopen-box .form-error {
  margin-top: 8px;
  background: transparent;
  border: none;
  padding: 0;
}

.reopen-actions {
  display: flex;
  justify-content: flex-end;
  gap: 7px;
  margin-top: 9px;
}

.closed-feedback-card,
.waiting-card,
.tech-done-card {
  text-align: center;
  padding-top: 24px;
}

.finished-mark {
  width: 52px;
  height: 52px;
  display: grid;
  place-items: center;
  margin: 0 auto 11px;
  border-radius: 50%;
  background: var(--green-soft);
  color: var(--green);
  border: 1px solid #cfe1d7;
}

.finished-mark.amber {
  background: var(--amber-soft);
  color: var(--amber-deep);
  border-color: #efd9b3;
}

.closed-feedback-card h2,
.waiting-card h2,
.tech-done-card h2 {
  font-family: var(--font-serif);
  font-size: 20px;
  font-weight: 700;
  line-height: 1.45;
}

.finished-desc,
.waiting-card > p,
.tech-done-card > p {
  margin: 7px auto 0;
  max-width: 290px;
  color: var(--muted);
  font-size: 12.5px;
  line-height: 1.8;
}

.accepted-rating {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 9px;
  margin-top: 15px;
}

.accepted-rating strong {
  font-size: 25px;
  font-weight: 700;
  color: var(--ink);
  line-height: 1;
  font-variant-numeric: tabular-nums;
}

.accepted-rating small {
  color: var(--muted);
  font-size: 12px;
  font-weight: 500;
}

.closed-feedback-card blockquote,
.tech-done-card blockquote {
  margin: 10px 0 0;
  padding: 10px 12px;
  border-radius: 10px;
  background: #f8f4ea;
  border: 1px solid #ede3d1;
  text-align: left;
}

.timeline-mini {
  margin-top: 15px;
  padding-top: 12px;
  border-top: 1px solid var(--line);
  display: flex;
  flex-direction: column;
  gap: 7px;
  text-align: left;
}

.timeline-mini div {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  font-size: 11.5px;
  line-height: 1.6;
}

.timeline-mini span {
  color: var(--muted-light);
}

.timeline-mini strong {
  color: var(--ink-soft);
  font-weight: 600;
}

.waiting-icon {
  width: 52px;
  height: 52px;
  display: grid;
  place-items: center;
  margin: 0 auto 12px;
  border-radius: 15px;
  background: #f2ebdc;
  border: 1px solid #e5d9c3;
  color: #826d4d;
}

.waiting-facts {
  margin-top: 17px;
  text-align: left;
}

.progress-tabs {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 4px;
  padding: 3px;
  border-radius: 10px;
  background: #f0eadc;
  margin-bottom: 11px;
}

.progress-tabs button {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  height: 32px;
  border-radius: 7px;
  font-size: 12px;
  font-weight: 600;
  color: var(--muted);
}

.progress-tabs button.active {
  background: var(--surface);
  color: var(--green-deep);
  font-weight: 680;
  box-shadow: var(--shadow-xs);
}

.progress-tabs button:disabled {
  opacity: 0.6;
}

.progress-card .textarea,
.resolve-card .textarea {
  min-height: 84px;
  font-size: 13px;
  background: #fffefb;
}

.progress-card .full-btn {
  margin-top: 10px;
}

.resolve-card .field {
  margin-bottom: 10px;
}

.resolve-card .form-error {
  margin-bottom: 9px;
}

.pending-voice {
  padding: 11px;
  border-radius: 11px;
  background: #f8f4eb;
  border: 1px solid #e8decc;
}

.pending-title,
.ready-caption {
  display: flex;
  align-items: center;
  gap: 5px;
  color: var(--green);
  font-size: 12px;
  font-weight: 650;
  margin-bottom: 8px;
}

.pending-voice blockquote {
  margin: 10px 0 0;
  padding-left: 10px;
  border-left: 2px solid #d6b983;
  font-family: var(--font-serif);
  font-size: 13px;
  line-height: 1.85;
  font-weight: 600;
  color: #3e514a;
}

.pending-actions {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 10px;
}

.upload-progress-btn {
  display: flex;
  margin: 7px auto 0;
  font-size: 12px;
}

.voice-progress-hint {
  margin-top: 8px;
  color: var(--muted-light);
  font-size: 10.5px;
  line-height: 1.7;
}

.detail-loading {
  padding-top: 8px;
}

.detail-load-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 355px;
  gap: 22px;
  margin-top: 25px;
}

.detail-load-main {
  display: flex;
  flex-direction: column;
  gap: 17px;
}

.load-block {
  padding: 25px;
}

.load-side {
  padding: 20px;
}

.detail-error {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  padding: 65px 24px 70px;
}

.error-emblem {
  width: 68px;
  height: 68px;
  display: grid;
  place-items: center;
  border-radius: 19px;
  background: var(--red-soft);
  color: var(--red);
  border: 1px solid #efc9bc;
  margin-bottom: 17px;
}

.detail-error h2 {
  font-family: var(--font-serif);
  font-size: 25px;
  font-weight: 700;
}

.detail-error p {
  margin-top: 7px;
  color: var(--muted);
  font-size: 13.5px;
  line-height: 1.8;
  max-width: 420px;
}

.detail-error .error-actions {
  display: flex;
  gap: 10px;
  margin-top: 22px;
}

/* ==================== v1.1 回声聚合 / 历史回声 / 并单状态 ==================== */
.echo-tag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 7px;
  border-radius: 5px;
  color: #87511a;
  background: #f9e8cf;
  border: 1px solid #eed3a8;
  font-size: 11px;
  font-weight: 650;
  line-height: 1.5;
}

.merged-meta {
  color: #76552f;
  font-weight: 600;
}

.echo-cluster-card {
  background: #fcf7ed;
  border-color: #ead6b4;
  box-shadow: none;
}

.echo-cluster-intro {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 11px 13px;
  margin-bottom: 12px;
  border-radius: 11px;
  background: #f9edd8;
  border: 1px solid #efd8ad;
  color: #6e4a20;
}

.echo-cluster-intro p {
  font-size: 12.5px;
  line-height: 1.75;
}

.echo-cluster-intro strong {
  font-size: 15px;
  font-weight: 700;
  color: #8f5013;
}

.echo-ripple {
  position: relative;
  flex-shrink: 0;
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
}

.echo-ripple i {
  position: absolute;
  border: 1.5px solid #c78b3b;
  border-radius: 50%;
}

.echo-ripple i:nth-child(1) { inset: 15px; background: #d58b33; border-color: #d58b33; }
.echo-ripple i:nth-child(2) { inset: 8px; opacity: 0.62; }
.echo-ripple i:nth-child(3) { inset: 1px; opacity: 0.32; }

.echo-child {
  padding: 12px 13px 10px;
  border-radius: 11px;
  background: #fffdf8;
  border: 1px solid #eadfcb;
}

.echo-child + .echo-child {
  margin-top: 8px;
}

.echo-child-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px 10px;
  color: var(--muted);
  font-size: 11.5px;
}

.echo-child-no,
.case-no,
.merge-no {
  font-family: "SFMono-Regular", Consolas, "Liberation Mono", monospace;
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.01em;
}

.echo-child-no {
  color: #86541d;
  padding: 1px 5px;
  background: #f9ecd7;
  border-radius: 4px;
}

.echo-child-person {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: var(--ink-soft);
  font-weight: 600;
}

.echo-child-time {
  margin-left: auto;
  color: var(--muted-light);
  font-size: 11px;
}

.echo-child-desc {
  margin-top: 8px;
  color: #40534c;
  font-family: var(--font-serif);
  font-size: 14.5px;
  line-height: 1.85;
  font-weight: 600;
  padding-left: 10px;
  border-left: 2px solid #d8b06d;
}

.echo-child-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: 8px;
  color: var(--muted-light);
  font-size: 11px;
}

.echo-source {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.echo-trace-link {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: #76552f;
  font-weight: 650;
  font-size: 11px;
}

.echo-trace-link:hover {
  text-decoration: underline;
  text-underline-offset: 2px;
}

.history-echo-card {
  background: #f8fbf8;
  border-color: #d7e4db;
  box-shadow: none;
}

.section-kicker.green svg {
  color: var(--green-bright);
}

.case-list {
  display: flex;
  flex-direction: column;
  gap: 9px;
}

.case-item {
  padding: 13px 14px 11px;
  background: #fffefa;
  border: 1px solid #dfe9e1;
  border-radius: 11px;
}

.case-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.case-id-line {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px 8px;
}

.case-no {
  color: var(--green);
}

.same-place-tag {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 1px 6px;
  border-radius: 4px;
  background: var(--green-soft);
  color: var(--green);
  font-size: 10px;
  font-weight: 650;
}

.case-date {
  flex-shrink: 0;
  color: var(--muted-light);
  font-size: 10.5px;
  white-space: nowrap;
}

.case-item h3 {
  margin-top: 8px;
  color: var(--ink);
  font-size: 14.5px;
  line-height: 1.5;
  font-weight: 670;
}

.case-resolution {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  margin-top: 8px;
  padding: 8px 10px;
  border-radius: 8px;
  background: #f2f7f3;
}

.case-resolution-label {
  flex-shrink: 0;
  padding: 2px 6px;
  border-radius: 4px;
  color: var(--green);
  background: #e1eee7;
  font-size: 10.5px;
  font-weight: 700;
  line-height: 1.55;
}

.case-resolution p {
  color: #40584d;
  font-size: 12.5px;
  line-height: 1.75;
}

.case-foot {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-top: 8px;
  color: var(--muted);
  font-size: 11px;
}

.case-stars {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: #b66d22;
  font-weight: 600;
}

.history-loading {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.history-skeleton {
  padding: 12px;
  border: 1px solid #dfe9e1;
  border-radius: 10px;
}

.merged-summary {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  margin-top: 13px;
  padding: 11px 12px;
  border-radius: 10px;
  background: #f8ecda;
  border: 1px solid #ecd5b2;
  color: #795329;
}

.merged-summary > svg {
  flex-shrink: 0;
  margin-top: 2px;
  color: #a56828;
}

.merged-summary p {
  font-size: 12.5px;
  font-weight: 650;
  line-height: 1.65;
}

.merged-summary div > span {
  display: block;
  margin-top: 2px;
  color: #8a6d4d;
  font-size: 11px;
  line-height: 1.65;
}

.merged-parent-link {
  display: inline-block;
  margin: 0 2px;
  padding: 0 4px;
  border-radius: 4px;
  background: rgba(255, 253, 248, 0.8);
  color: #844e14;
  font-family: "SFMono-Regular", Consolas, "Liberation Mono", monospace;
  font-size: 11.5px;
  font-weight: 700;
}

.merged-parent-link:hover {
  text-decoration: underline;
  text-underline-offset: 2px;
}

.merge-card {
  border-color: #ead1aa;
  background: #fefbf4;
}

.merge-candidate {
  padding: 12px 12px 11px;
  border-radius: 11px;
  background: #fbf3e3;
  border: 1px solid #ecd4ad;
}

.merge-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.merge-no {
  color: #89501a;
}

.merge-candidate h3 {
  margin-top: 8px;
  color: var(--ink);
  font-size: 14px;
  line-height: 1.5;
  font-weight: 680;
}

.merge-desc {
  margin-top: 4px;
  color: #59675f;
  font-size: 12px;
  line-height: 1.75;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.merge-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 10px;
  margin-top: 8px;
  color: var(--muted);
  font-size: 11px;
}

.merge-meta span {
  display: inline-flex;
  align-items: center;
  gap: 3px;
}

.merge-echo-count {
  color: #87511a;
  font-weight: 650;
}

.merge-resonance-count {
  color: #9e4f40;
  font-weight: 650;
}

.merge-btn {
  width: 100%;
  margin-top: 10px;
  min-height: 34px;
  font-size: 12px;
}

.merge-explain {
  margin-top: 10px;
  color: #917b5d;
  font-size: 10.5px;
  line-height: 1.7;
}

.merge-loading {
  padding: 12px;
  border: 1px solid #ecd4ad;
  border-radius: 11px;
  background: #fbf3e3;
}

.merge-card .form-error .link-inline {
  margin-left: auto;
  color: var(--red-deep);
}

.node-taupe {
  background: #f2e9dc;
  color: #76552f;
  border-color: #e4d5c0;
}

/* ==================== v1.2 共鸣回声 · 有温度的作证 ==================== */
.resonance-tag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 7px;
  border-radius: 5px;
  color: #954b3d;
  background: #fbe5da;
  border: 1px solid #f1cdbf;
  font-size: 11px;
  font-weight: 650;
  line-height: 1.5;
}

.node-rose {
  background: #fbe6dc;
  color: #a45142;
  border-color: #f2d0c3;
}

.section-kicker.rose {
  color: #984c3d;
}

.section-kicker.rose svg {
  color: #bd6a55;
}

.resonance-echo-card {
  background: #fdf8f3;
  border-color: #f0d7cb;
  box-shadow: none;
}

.resonance-echo-intro {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 12px;
  margin-bottom: 11px;
  color: #75493f;
  background: #fbede4;
  border: 1px solid #f2d8cb;
  border-radius: 11px;
}

.resonance-echo-intro p {
  font-size: 12.5px;
  line-height: 1.75;
}

.resonance-echo-intro strong {
  color: #9e4b3b;
  font-size: 15px;
  font-weight: 700;
}

.resonance-wave-icon {
  position: relative;
  flex-shrink: 0;
  width: 43px;
  height: 43px;
  display: grid;
  place-items: center;
  color: #a95947;
}

.resonance-wave-icon i {
  position: absolute;
  border: 1px solid #cf8b76;
  border-radius: 50%;
  opacity: 0.55;
}

.resonance-wave-icon i:nth-child(1) { inset: 10px; background: #f8e4d7; opacity: 0.9; }
.resonance-wave-icon i:nth-child(2) { inset: 1px; opacity: 0.34; }
.resonance-wave-icon svg { position: relative; z-index: 1; }

.resonance-item-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.resonance-item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 11px 12px 10px;
  background: #fffefa;
  border: 1px solid #eeddd2;
  border-radius: 11px;
}

.resonance-avatar {
  flex-shrink: 0;
  width: 33px;
  height: 33px;
  display: grid;
  place-items: center;
  border-radius: 10px;
  color: #884c3d;
  background: #f8e3d7;
  border: 1px solid #f0d0c1;
  font-family: var(--font-serif);
  font-size: 17px;
  font-weight: 700;
}

.resonance-item-body {
  min-width: 0;
  flex: 1;
}

.resonance-item-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 8px;
}

.resonance-item-head strong {
  color: #283e36;
  font-size: 13px;
  font-weight: 680;
}

.resonance-item-head > span {
  color: #8a8178;
  font-size: 10.5px;
}

.resonance-item-head time {
  margin-left: auto;
  color: #a39b90;
  font-size: 10.5px;
}

.resonance-item-note {
  display: flex;
  align-items: flex-start;
  gap: 4px;
  margin-top: 4px;
  color: #4e5148;
  font-family: var(--font-serif);
  font-size: 14px;
  font-weight: 600;
  line-height: 1.75;
}

.resonance-item-note svg {
  flex-shrink: 0;
  margin-top: 4px;
  color: #c98875;
}

.resonance-voice-proof {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 9px;
  margin-top: 7px;
  padding: 5px 8px;
  border-radius: 7px;
  color: #915546;
  background: #fbefe8;
  font-size: 10.5px;
  line-height: 1.55;
}

.resonance-voice-proof span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.finished-mark.rose {
  background: #fbe5da;
  color: #a85a48;
  border-color: #efcfc1;
}

.resonance-follow-card {
  text-align: center;
  padding-top: 24px;
}

.resonance-follow-card h2 {
  color: var(--ink);
  font-family: var(--font-serif);
  font-size: 20px;
  font-weight: 700;
  line-height: 1.45;
}

.my-resonance-quote {
  display: flex;
  align-items: flex-start;
  gap: 5px;
  margin-top: 13px;
  padding: 10px 12px;
  text-align: left;
  background: #fbede4;
  border: 1px solid #f0d4c6;
  border-radius: 10px;
  color: #714a40;
  font-family: var(--font-serif);
  font-size: 13.5px;
  font-weight: 600;
  line-height: 1.75;
}

.my-resonance-quote svg {
  flex-shrink: 0;
  margin-top: 4px;
  color: #bd7663;
}

@media (max-width: 760px) {
  .resonance-item-head time { width: 100%; margin-left: 0; }
  .resonance-echo-intro { align-items: flex-start; }
}

.finished-mark.taupe {
  background: #f5ead9;
  color: #8a5a26;
  border-color: #e9d4b3;
}

.merged-feedback-card {
  text-align: center;
  padding-top: 24px;
}

.merged-feedback-card h2 {
  font-family: var(--font-serif);
  font-size: 20px;
  font-weight: 700;
  line-height: 1.45;
}

.merged-parent-btn {
  margin-top: 16px;
  white-space: normal;
  line-height: 1.4;
  padding-top: 6px;
  padding-bottom: 6px;
}

@media (max-width: 1120px) {
  .detail-grid,
  .detail-load-grid {
    grid-template-columns: minmax(0, 1fr) 320px;
    gap: 16px;
  }
  .detail-card {
    padding: 20px 20px 21px;
  }
}

@media (max-width: 940px) {
  .detail-grid,
  .detail-load-grid {
    grid-template-columns: 1fr;
  }
  .detail-side {
    position: static;
    order: -1;
  }
  .detail-header {
    margin-bottom: 18px;
  }
}

@media (max-width: 600px) {
  .detail-page {
    padding-top: 16px;
  }
  .detail-card {
    padding: 18px 16px 19px;
  }
  .fact-grid {
    grid-template-columns: 1fr;
  }
  .description-text {
    font-size: 15.5px;
    padding-left: 12px;
  }
  .card-section-head {
    gap: 8px;
  }
  .section-hint {
    white-space: normal;
    text-align: right;
  }
  .ai-head {
    flex-direction: column;
    gap: 9px;
  }
  .timeline-time {
    margin-left: 0;
    flex-basis: 100%;
  }
  .comment-foot {
    flex-direction: column;
    align-items: stretch;
  }
  .comment-foot .btn {
    align-self: flex-end;
  }
  .detail-header h1 {
    font-size: 27px;
  }
  .detail-meta-line {
    gap: 7px 14px;
  }
  .aside-overline {
    display: none;
  }
  .status-card-top {
    justify-content: flex-start;
  }
  .detail-topbar {
    margin-bottom: 9px;
  }
}

.recurrence-tag { display: inline-flex; align-items: center; gap: 4px; padding: 2px 7px; border-radius: 5px; color: #8d4e38; background: #fce9dc; border: 1px solid #edcfb5; font-size: 10px; font-weight: 600; text-decoration: none; }
.recurrence-tag:hover { background: #f8ddcc; }
</style>
