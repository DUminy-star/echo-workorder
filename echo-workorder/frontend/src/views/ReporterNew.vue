<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  AudioLines,
  PenLine,
  Mic,
  Square,
  Upload,
  X,
  Sparkles,
  CheckCircle2,
  ShieldAlert,
  Send,
  Info,
  LockKeyhole,
  FileAudio,
  RotateCcw,
  LoaderCircle,
  CircleAlert,
  ArrowRight,
  ScanText,
  Plus,
  RadioTower,
  AudioWaveform,
  Waves,
  Quote,
  Bot,
  MessageCircleQuestion,
  CornerDownRight,
  WandSparkles,
} from 'lucide-vue-next'
import VoicePlayer from '../components/VoicePlayer.vue'
import { useVoiceRecorder } from '../composables/useVoiceRecorder'
import { aiApi, metaApi, ticketApi } from '../api'
import { useToastStore } from '../stores/toast'
import { useAuthStore } from '../stores/auth'
import {
  URGENCY_META,
  URGENCY_ORDER,
  STATUS_META,
  formatDateTime,
  formatTimer,
  formatDurationMs,
  formatFileSize,
  initials,
} from '../utils/format'

const router = useRouter()
const toast = useToastStore()
const auth = useAuthStore()

const mode = ref('voice')
const categories = ref([])
const locations = ref([])
const metaError = ref('')
const textInput = ref('')
const selectedFile = ref(null)
const localAudioUrl = ref('')
const fileInput = ref(null)
const analyzing = ref(false)
const analysisError = ref('')
const draft = ref(null)
const submitting = ref(false)
const formError = ref('')
const submitted = ref(null)
const resonated = ref(null)
const resonatingId = ref(null)
const resonanceError = ref('')
const resonanceNotes = reactive({})
const interview = ref(null)
const interviewTurns = ref([])
const interviewBase = ref('')
const interviewAnswer = ref('')
const interviewLoading = ref(false)
const interviewError = ref('')

const form = reactive({
  title: '',
  description: '',
  categoryId: '',
  locationId: '',
  locationText: '',
  urgency: 'NORMAL',
  safetyFlag: false,
})

const fieldErrors = reactive({ title: '', description: '', categoryId: '', location: '', urgency: '' })

const urgencyOptions = URGENCY_ORDER.map((value) => ({
  value,
  label: URGENCY_META[value].label,
  tone: URGENCY_META[value].tone,
  hint: { LOW: '可稍后处理', NORMAL: '按常规排队', HIGH: '请优先安排', CRITICAL: '需要立即响应' }[value],
}))

const locationGroups = computed(() => {
  const map = new Map()
  for (const loc of locations.value) {
    if (!map.has(loc.building)) map.set(loc.building, [])
    map.get(loc.building).push(loc)
  }
  return Array.from(map.entries()).map(([building, items]) => ({ building, items }))
})

const selectedCategory = computed(() => categories.value.find((c) => Number(c.id) === Number(form.categoryId)) || null)
const careTip = computed(() => selectedCategory.value?.safetyTip || draft.value?.careTips || '')
const similarCandidates = computed(() => draft.value?.similarTickets || [])
const resonatedNote = computed(() => {
  if (!resonated.value) return ''
  return (resonated.value.resonances || []).find((item) => item.reporterId === auth.user?.id)?.note || ''
})
const resonatedWithVoice = computed(() => {
  if (!resonated.value) return false
  return (resonated.value.resonances || []).some((item) => item.reporterId === auth.user?.id && item.voiceId)
})
const currentEngineMeta = computed(() => {
  if (!draft.value) return ''
  const parts = []
  if (draft.value.asrEngine) parts.push(draft.value.asrEngine)
  if (draft.value.elapsedMs) parts.push(`${(draft.value.elapsedMs / 1000).toFixed(1)} 秒完成`)
  return parts.join(' · ')
})

function revokeLocalUrl() {
  if (localAudioUrl.value) {
    URL.revokeObjectURL(localAudioUrl.value)
    localAudioUrl.value = ''
  }
}

function clearDraftState() {
  draft.value = null
  analysisError.value = ''
  formError.value = ''
  submitted.value = null
  resonated.value = null
  resonatingId.value = null
  resonanceError.value = ''
  interview.value = null
  interviewTurns.value = []
  interviewBase.value = ''
  interviewAnswer.value = ''
  interviewLoading.value = false
  interviewError.value = ''
  Object.keys(resonanceNotes).forEach((key) => { delete resonanceNotes[key] })
  Object.keys(fieldErrors).forEach((k) => { fieldErrors[k] = '' })
}

function resetForm() {
  form.title = ''
  form.description = ''
  form.categoryId = ''
  form.locationId = ''
  form.locationText = ''
  form.urgency = 'NORMAL'
  form.safetyFlag = false
}

function clearSelectedFile() {
  revokeLocalUrl()
  selectedFile.value = null
  if (fileInput.value) fileInput.value.value = ''
}

function selectFile(file) {
  if (!file) return
  if (file.size > 25 * 1024 * 1024) {
    analysisError.value = '音频文件超过 25MB，请缩短录音或选择更小的文件。'
    draft.value = null
    return
  }
  revokeLocalUrl()
  selectedFile.value = file
  localAudioUrl.value = URL.createObjectURL(file)
  clearDraftState()
  resetForm()
}

function onChooseFile(event) {
  const file = event.target.files && event.target.files[0]
  if (file) selectFile(file)
  event.target.value = ''
}

const {
  recording,
  seconds,
  error: recorderError,
  start: startRecording,
  stop: stopRecording,
  cancel: cancelRecording,
} = useVoiceRecorder((file) => {
  selectFile(file)
  analyzeVoice()
})

async function toggleRecording() {
  if (analyzing.value) return
  if (recording.value) {
    stopRecording()
  } else {
    clearSelectedFile()
    clearDraftState()
    resetForm()
    analysisError.value = ''
    await startRecording()
  }
}

function setMode(next) {
  if (mode.value === next || recording.value || analyzing.value) return
  mode.value = next
  clearDraftState()
  resetForm()
  if (next === 'voice') {
    clearSelectedFile()
  } else {
    clearSelectedFile()
  }
}

function applyDraft(data) {
  draft.value = data
  form.title = data.title || ''
  form.description = data.description || data.transcript || ''
  form.categoryId = data.categoryId || ''
  form.locationId = data.locationId || ''
  form.locationText = data.locationId ? (data.locationText || data.locationName || '') : (data.locationText || '')
  form.urgency = data.urgency || 'NORMAL'
  form.safetyFlag = Boolean(data.safetyFlag)
  formError.value = ''
  Object.keys(fieldErrors).forEach((k) => { fieldErrors[k] = '' })
}

function adoptInterviewDraft(serverDraft) {
  const previous = draft.value || {}
  applyDraft({
    ...serverDraft,
    voiceId: previous.voiceId || null,
    durationMs: previous.durationMs ?? null,
    elapsedMs: previous.elapsedMs ?? null,
    asrEngine: previous.asrEngine || serverDraft.asrEngine,
  })
}

async function startInterview(data) {
  interview.value = null
  interviewTurns.value = []
  interviewAnswer.value = ''
  interviewError.value = ''
  interviewBase.value = data.transcript || form.description || ''
  if (!interviewBase.value.trim()) return
  interviewLoading.value = true
  try {
    interview.value = await aiApi.interview({ text: interviewBase.value, turns: [] })
  } catch (e) {
    interviewError.value = e.message || '回声接线员暂时没有听清，请直接核对下方初稿或稍后重试'
  } finally {
    interviewLoading.value = false
  }
}

async function submitInterviewAnswer(preset = null) {
  if (interviewLoading.value || !interview.value || interview.value.complete) return
  const answer = String(preset ?? interviewAnswer.value).trim()
  if (!answer) return
  const turn = { questionId: interview.value.questionId, answer, question: interview.value.question }
  const nextTurns = [...interviewTurns.value, turn]
  interviewLoading.value = true
  interviewError.value = ''
  try {
    const result = await aiApi.interview({
      text: interviewBase.value,
      turns: nextTurns.map(({ questionId, answer: value }) => ({ questionId, answer: value })),
    })
    interviewTurns.value = nextTurns
    interview.value = result
    interviewAnswer.value = ''
    adoptInterviewDraft(result.draft)
    toast.success(result.complete ? '回声接线员已完成澄清，初稿已更新' : '补充已采纳，初稿更新并继续追问')
  } catch (e) {
    interviewError.value = e.message || '这次补充暂时没送达，请稍后再试，或在下方直接手动填写'
  } finally {
    interviewLoading.value = false
  }
}

function skipInterviewQuestion() {
  submitInterviewAnswer('暂时不确定，稍后我在下方表单手动填写。')
}

async function analyzeVoice() {
  if (analyzing.value) return
  if (!selectedFile.value) {
    analysisError.value = '请先录制或选择一段语音。'
    return
  }
  analyzing.value = true
  clearDraftState()
  resetForm()
  try {
    const data = await aiApi.analyzeVoice(selectedFile.value)
    applyDraft(data)
    toast.success('语音已转写成工单初稿，请核对后提交')
    startInterview(data)
  } catch (e) {
    analysisError.value = e.message || '语音整理失败，请重试或改用文字报修'
  } finally {
    analyzing.value = false
  }
}

async function analyzeText() {
  if (analyzing.value) return
  const text = textInput.value.trim()
  if (!text) {
    analysisError.value = '请先用一段话描述现场情况。'
    return
  }
  analyzing.value = true
  clearDraftState()
  resetForm()
  try {
    const data = await aiApi.analyzeText(text)
    applyDraft(data)
    toast.success('文字已整理成工单初稿，请核对后提交')
    startInterview(data)
  } catch (e) {
    analysisError.value = e.message || '文字整理失败，请稍后重试'
  } finally {
    analyzing.value = false
  }
}

function onLocationChange() {
  if (form.locationId) {
    const loc = locations.value.find((item) => Number(item.id) === Number(form.locationId))
    form.locationText = loc?.fullName || ''
  }
  fieldErrors.location = ''
}

function toggleSafety() {
  form.safetyFlag = !form.safetyFlag
}

function validate() {
  Object.keys(fieldErrors).forEach((k) => { fieldErrors[k] = '' })
  let ok = true
  if (!form.title.trim()) {
    fieldErrors.title = '请填写工单标题'
    ok = false
  } else if (form.title.trim().length > 120) {
    fieldErrors.title = '标题不能超过 120 个字'
    ok = false
  }
  if (!form.categoryId) {
    fieldErrors.categoryId = '请选择故障类型'
    ok = false
  }
  if (!form.locationId && !form.locationText.trim()) {
    fieldErrors.location = '请选择标准地点，或填写具体位置说明'
    ok = false
  }
  if (!URGENCY_ORDER.includes(form.urgency)) {
    fieldErrors.urgency = '请选择紧急程度'
    ok = false
  }
  if (!form.description.trim()) {
    fieldErrors.description = '请填写现场描述'
    ok = false
  } else if (form.description.trim().length > 2000) {
    fieldErrors.description = '现场描述不能超过 2000 个字'
    ok = false
  }
  if (!ok) formError.value = '请先补充或修正下面标记的内容，再提交工单。'
  return ok
}

async function submitTicket() {
  if (submitting.value || !draft.value) return
  formError.value = ''
  if (!validate()) return
  submitting.value = true
  const draftRef = draft.value
  const payload = {
    title: form.title.trim(),
    description: form.description.trim(),
    categoryId: Number(form.categoryId),
    locationId: form.locationId ? Number(form.locationId) : null,
    locationText: form.locationId ? null : form.locationText.trim(),
    urgency: form.urgency,
    safetyFlag: form.safetyFlag,
    source: draftRef.voiceId ? 'VOICE' : 'TEXT',
    voiceId: draftRef.voiceId || null,
    aiConfidence: draftRef.confidence ?? null,
    aiSignals: Array.isArray(draftRef.signals) ? draftRef.signals.join('；').slice(0, 1000) : null,
  }
  try {
    const created = await ticketApi.create(payload)
    submitted.value = created
    toast.success(`报修已提交，工单号 ${created.ticketNo}`)
    window.scrollTo({ top: 0, behavior: 'smooth' })
  } catch (e) {
    formError.value = e.message || '提交失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}

function moveToDraftForm() {
  document.querySelector('.draft-form')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

async function resonateToCandidate(candidate) {
  if (resonatingId.value || !draft.value) return
  resonanceError.value = ''
  resonatingId.value = candidate.id
  try {
    const payload = { note: (resonanceNotes[candidate.id] || '').trim() || null }
    if (draft.value.voiceId) payload.voiceId = draft.value.voiceId
    const updated = await ticketApi.resonate(candidate.id, payload)
    resonated.value = updated
    toast.success(`共鸣已汇入 ${updated.ticketNo}，没有新建重复工单`)
    window.scrollTo({ top: 0, behavior: 'smooth' })
  } catch (e) {
    resonanceError.value = e.message || '共鸣暂时没有送达，请稍后重试或单独提交'
  } finally {
    resonatingId.value = null
  }
}

function resetAll() {
  if (recording.value) cancelRecording()
  clearDraftState()
  resetForm()
  clearSelectedFile()
  textInput.value = ''
  analysisError.value = ''
}

function switchToText() {
  mode.value = 'text'
  clearDraftState()
  resetForm()
  if (recording.value) cancelRecording()
}

onMounted(async () => {
  try {
    const meta = await metaApi.get()
    categories.value = meta.categories || []
    locations.value = meta.locations || []
  } catch (e) {
    metaError.value = e.message || '基础数据加载失败'
  }
})

onBeforeUnmount(() => {
  revokeLocalUrl()
})
</script>

<template>
  <div class="page-wrap report-page">
    <header class="page-head">
      <div>
        <h1 class="page-title">说出你看到的问题</h1>
        <p class="page-sub">用语音或文字描述现场，回声会先整理出工单初稿。地点、类型和紧急程度都可以在提交前修改。</p>
      </div>
      <div class="page-actions">
        <router-link to="/echo" class="btn btn-accent"><RadioTower :size="16" />先去回声广场看看</router-link>
        <router-link to="/my-tickets" class="btn btn-secondary">查看我的报修</router-link>
      </div>
    </header>

    <div v-if="metaError" class="form-error meta-error">
      <CircleAlert :size="17" />{{ metaError }}，请刷新页面重试。
    </div>

    <div class="report-grid">
      <section class="panel capture-panel">
        <div class="mode-tabs" role="tablist" aria-label="报修方式">
          <button
            type="button"
            role="tab"
            class="mode-tab"
            :class="{ active: mode === 'voice' }"
            :aria-selected="mode === 'voice'"
            :disabled="recording || analyzing"
            @click="setMode('voice')"
          >
            <AudioLines :size="17" />语音报修
          </button>
          <button
            type="button"
            role="tab"
            class="mode-tab"
            :class="{ active: mode === 'text' }"
            :aria-selected="mode === 'text'"
            :disabled="recording || analyzing"
            @click="setMode('text')"
          >
            <PenLine :size="16" />文字报修
          </button>
        </div>

        <div v-if="mode === 'voice'" class="voice-zone">
          <div class="mic-stage" :class="{ recording }">
            <span class="mic-ring ring-one" aria-hidden="true"></span>
            <span class="mic-ring ring-two" aria-hidden="true"></span>
            <button
              type="button"
              class="mic-button"
              :class="{ recording }"
              :aria-label="recording ? '结束录音' : '开始录音'"
              :disabled="analyzing"
              @click="toggleRecording"
            >
              <Square v-if="recording" :size="31" fill="currentColor" />
              <Mic v-else :size="41" :stroke-width="1.65" />
            </button>
          </div>

          <div class="mic-copy" aria-live="polite">
            <template v-if="recording">
              <h2>正在聆听，请慢慢说</h2>
              <p class="record-timer">{{ formatTimer(seconds) }}<span>再次点击结束录音</span></p>
            </template>
            <template v-else-if="analyzing">
              <h2>正在识别这段语音</h2>
              <p>转写完成后会自动生成工单初稿。</p>
            </template>
            <template v-else-if="draft && draft.voiceId">
              <h2>这段语音已经整理完成</h2>
              <p>可回放原声，并在右侧核对转写和初稿。</p>
            </template>
            <template v-else-if="selectedFile">
              <h2>语音已准备好</h2>
              <p>点击下方按钮开始识别，通常只需要几秒钟。</p>
            </template>
            <template v-else>
              <h2>点击麦克风，开始说话</h2>
              <p>说清地点、发生了什么、有没有危险，就像给维修师傅打电话一样。</p>
            </template>
          </div>

          <p v-if="recorderError" class="form-error recorder-error" role="alert"><CircleAlert :size="16" />{{ recorderError }}</p>

          <div v-if="!recording && !analyzing && !(draft && draft.voiceId)" class="upload-zone">
            <div class="or-line"><span>或使用已有录音</span></div>
            <input ref="fileInput" type="file" class="visually-hidden" accept="audio/wav,audio/mpeg,audio/mp4,audio/webm,audio/ogg,audio/flac,audio/aac,.wav,.mp3,.m4a,.webm,.ogg,.flac,.aac" @change="onChooseFile" />
            <button type="button" class="btn btn-secondary upload-btn" @click="fileInput?.click()">
              <Upload :size="16" />选择音频文件
            </button>
            <p class="upload-note">支持 WAV、MP3、M4A、WebM、OGG 等格式，文件不超过 25MB。</p>
          </div>

          <div v-if="selectedFile && !analyzing && !(draft && draft.voiceId)" class="selected-file">
            <div class="file-song">
              <div class="file-icon"><FileAudio :size="24" :stroke-width="1.6" /></div>
              <div class="file-info">
                <strong>{{ selectedFile.name }}</strong>
                <span>{{ formatFileSize(selectedFile.size) }} · 等待识别</span>
              </div>
              <button type="button" class="icon-btn" aria-label="移除音频" @click="clearSelectedFile(); clearDraftState(); resetForm()">
                <X :size="17" />
              </button>
            </div>
            <audio v-if="localAudioUrl" class="local-audio" :src="localAudioUrl" controls></audio>
            <button type="button" class="btn btn-primary btn-lg analyze-btn" @click="analyzeVoice">
              <Sparkles :size="18" />开始识别并整理
            </button>
          </div>

          <div v-if="draft && draft.voiceId && !submitted" class="voice-ready">
            <div class="ready-caption"><CheckCircle2 :size="16" />转写完成<span v-if="draft.durationMs"> · 录音 {{ formatDurationMs(draft.durationMs) }}</span></div>
            <VoicePlayer :voice-id="draft.voiceId" :duration-ms="draft.durationMs" />
            <button type="button" class="btn btn-ghost btn-sm ready-reset" @click="resetAll">
              <RotateCcw :size="14" />重新录入
            </button>
          </div>

          <div class="local-note">
            <LockKeyhole :size="14" :stroke-width="1.8" />
            <span>语音保存在本机服务中，只用于这段工单的转写与处理留痕。</span>
          </div>
        </div>

        <div v-else class="text-zone">
          <div class="text-intro">
            <div class="text-icon"><PenLine :size="21" :stroke-width="1.7" /></div>
            <div>
              <h2>把现场写下来</h2>
              <p>不用考虑格式，像发消息一样说清楚就行。</p>
            </div>
          </div>
          <label class="field">
            <span class="field-label">现场描述 <small>{{ textInput.length }} / 2000</small></span>
            <textarea
              v-model="textInput"
              class="textarea text-area"
              rows="9"
              maxlength="2000"
              placeholder="例如：第二教学楼305教室的空调不制冷，吹出来的都是热风，下午还有考试，麻烦尽快来看一下。"
              :disabled="analyzing || Boolean(draft) || Boolean(submitted)"
            ></textarea>
          </label>
          <button
            v-if="!draft && !submitted"
            type="button"
            class="btn btn-primary btn-lg text-analyze"
            :disabled="analyzing || !textInput.trim()"
            @click="analyzeText"
          >
            <LoaderCircle v-if="analyzing" :size="18" class="spin" />
            <Sparkles v-else :size="18" />
            {{ analyzing ? '正在整理…' : '智能整理成工单初稿' }}
          </button>
          <button v-if="draft && !submitted" type="button" class="btn btn-ghost btn-sm text-reset" @click="resetAll">
            <RotateCcw :size="14" />重新输入
          </button>
          <div v-if="analysisError && mode === 'text'" class="form-error recorder-error" role="alert"><CircleAlert :size="16" />{{ analysisError }}</div>
          <div class="sample-phrase text-sample">
            <span>可以这样描述</span>
            <p>“第一教学楼203教室靠窗的两盏灯一直闪，晚自习有点晃眼，其他灯正常。”</p>
          </div>
        </div>
      </section>

      <section class="panel draft-panel">
        <!-- 提交成功 -->
        <div v-if="submitted" class="submit-success">
          <div class="success-mark"><CheckCircle2 :size="41" :stroke-width="1.7" /></div>
          <p class="success-kicker">提交成功</p>
          <h2>工单已进入调度队列</h2>
          <p class="success-desc">报修已记录，调度员看到后会安排合适的维修人员。你可以在“我的报修”里持续查看进度。</p>
          <div class="success-ticket">
            <div>
              <span>工单编号</span>
              <strong>{{ submitted.ticketNo }}</strong>
            </div>
            <div>
              <span>当前状态</span>
              <strong>待派单</strong>
            </div>
            <div class="wide">
              <span>故障概要</span>
              <strong>{{ submitted.title }}</strong>
            </div>
          </div>
          <div class="success-actions">
            <button type="button" class="btn btn-primary btn-lg" @click="router.push(`/tickets/${submitted.id}`)">
              查看工单进度 <ArrowRight :size="18" />
            </button>
            <button type="button" class="btn btn-secondary btn-lg" @click="resetAll">
              <Plus :size="17" />继续报修
            </button>
          </div>
        </div>

        <!-- v1.2 共鸣成功：没有新建重复票，声音汇入既有主工单 -->
        <div v-else-if="resonated" class="resonance-success">
          <div class="resonance-success-mark" aria-hidden="true">
            <i></i><i></i><i></i>
            <span><RadioTower :size="34" :stroke-width="1.6" /></span>
          </div>
          <p class="success-kicker resonance-kicker">共鸣已抵达</p>
          <h2>不用再建一张重复工单，<br />你的声音已经汇入。</h2>
          <p class="success-desc">
            你的{{ resonatedWithVoice ? '补充和报修原声' : '补充' }}已成为
            <strong>{{ resonated.ticketNo }}</strong> 的第 {{ resonated.resonanceCount }} 声共鸣。
            调度员与维修师傅都会看见：这件事，不止一个人在等。
          </p>
          <blockquote v-if="resonatedNote" class="resonated-quote">
            <Quote :size="17" :stroke-width="1.7" />
            <span>“{{ resonatedNote }}”</span>
            <small>—— {{ auth.user?.displayName }}</small>
          </blockquote>
          <div class="success-ticket resonance-ticket">
            <div>
              <span>声音去向</span>
              <strong>{{ resonated.ticketNo }}</strong>
            </div>
            <div>
              <span>此刻共鸣</span>
              <strong>{{ resonated.resonanceCount }} 声</strong>
            </div>
            <div class="wide">
              <span>主工单进展</span>
              <strong>{{ STATUS_META[resonated.status]?.label }} · {{ resonated.title }}</strong>
            </div>
          </div>
          <p class="resonance-saved-note"><CheckCircle2 :size="14" /> 未新建重复工单，只把关切汇入了一次处理。</p>
          <div class="success-actions">
            <button type="button" class="btn btn-primary btn-lg" @click="router.push(`/tickets/${resonated.id}`)">
              去主工单看看 <ArrowRight :size="18" />
            </button>
            <button type="button" class="btn btn-secondary btn-lg" @click="resetAll">
              <Plus :size="17" />继续新的报修
            </button>
          </div>
        </div>

        <!-- 分析中 -->
        <div v-else-if="analyzing" class="analysis-state">
          <div class="analysis-orbit">
            <span class="orbit-ring"></span>
            <LoaderCircle :size="36" :stroke-width="1.6" class="spin orbit-icon" />
          </div>
          <h2>{{ mode === 'voice' ? '正在听清，并在整理' : '正在读懂你的描述' }}</h2>
          <p>{{ mode === 'voice' ? '语音转写完成后，会自动识别地点、故障类型和紧急程度。' : '正在匹配地点、故障类型和需要注意的安全风险。' }}</p>
          <div class="analysis-steps" aria-hidden="true">
            <span class="on">理解现场描述</span><i></i><span class="on">匹配地点类型</span><i></i><span>生成可核对初稿</span>
          </div>
        </div>

        <!-- 分析失败 -->
        <div v-else-if="analysisError && !draft" class="analysis-error-state">
          <div class="error-mark"><CircleAlert :size="31" :stroke-width="1.7" /></div>
          <h2>这次没能完成整理</h2>
          <p>{{ analysisError }}</p>
          <div class="error-actions">
            <button v-if="mode === 'voice' && selectedFile" type="button" class="btn btn-primary" @click="analyzeVoice">
              <RotateCcw :size="16" />再试一次
            </button>
            <button v-if="mode === 'voice'" type="button" class="btn btn-secondary" @click="switchToText">
              <PenLine :size="16" />改用文字报修
            </button>
          </div>
        </div>

        <!-- 还没有整理结果 -->
        <div v-else-if="!draft" class="draft-placeholder">
          <div class="placeholder-emblem">
            <span class="emblem-ring r1"></span>
            <span class="emblem-ring r2"></span>
            <div class="emblem-core"><ScanText :size="34" :stroke-width="1.55" /></div>
          </div>
          <h2>整理结果会出现在这里</h2>
          <p class="placeholder-lead">说清这三件事，整理会更准确：</p>
          <ol class="guidance-list">
            <li><span>地点</span><div><strong>在哪里</strong><p>楼栋、楼层、房间或具体区域</p></div></li>
            <li><span>现象</span><div><strong>发生了什么</strong><p>漏水、灯闪、门锁卡住、设备没反应……</p></div></li>
            <li><span>影响</span><div><strong>有没有危险或紧急影响</strong><p>地面积水、冒烟、即将上课或考试等</p></div></li>
          </ol>
          <div class="placeholder-foot"><Info :size="15" />整理只负责提出建议，最终提交的内容由你确认。</div>
        </div>

        <!-- 初稿表单 -->
        <div v-else class="draft-ready">
          <header class="draft-head">
            <div>
              <p class="draft-kicker"><Sparkles :size="15" />智能整理初稿</p>
              <h2>先核对，再提交</h2>
            </div>
            <span class="review-badge" :class="{ manual: draft.needsManualReview }">
              {{ draft.needsManualReview ? '建议人工核对' : '信息较完整' }}
            </span>
          </header>

          <!-- v1.4 回声接线员：最多三轮可解释追问，回答重新进入分诊，初稿始终由本人核对 -->
          <section class="echo-interview" :class="{ complete: interview?.complete, thinking: interviewLoading }" aria-label="回声接线员多轮澄清">
            <header class="interview-head">
              <div class="interview-bot" aria-hidden="true"><i></i><i></i><Bot :size="22" :stroke-width="1.7" /></div>
              <div class="interview-heading">
                <div class="interview-name"><strong>回声接线员</strong><span><WandSparkles :size="12" />多轮澄清</span></div>
                <p>听出初稿里还模糊的地方，最多追问 3 次；你的回答会并入原话重新整理，下方初稿实时更新。</p>
              </div>
              <span v-if="interview" class="interview-round">{{ interview.complete ? '已听懂' : `第 ${interview.round + 1} / ${interview.maxRounds} 问` }}</span>
            </header>

            <div v-if="interviewError" class="interview-error" role="alert">
              <CircleAlert :size="15" /><span>{{ interviewError }}</span>
              <button v-if="!interview" type="button" @click="startInterview(draft)">再听一次</button>
            </div>
            <div v-else-if="interviewLoading && !interview" class="interview-thinking">
              <span class="thinking-dots"><i></i><i></i><i></i></span>
              <p>正在读你的第一句话，听听还缺哪一条线索…</p>
            </div>
            <template v-else-if="interview">
              <div v-if="interviewTurns.length" class="interview-thread">
                <template v-for="(turn, index) in interviewTurns" :key="`${turn.questionId}-${index}`">
                  <div class="interview-line assistant">
                    <div class="line-mark"><Bot :size="15" /></div>
                    <div class="line-bubble"><small>回声接线员 · 第 {{ index + 1 }} 问</small><p>{{ turn.question }}</p></div>
                  </div>
                  <div class="interview-line user">
                    <div class="line-bubble"><small>{{ auth.user?.displayName || '我的回答' }}</small><p>{{ turn.answer }}</p></div>
                    <div class="line-mark mine">{{ initials(auth.user?.displayName || '我') }}</div>
                  </div>
                </template>
              </div>

              <div v-if="!interview.complete" class="interview-current">
                <div class="interview-line assistant">
                  <div class="line-mark"><Bot :size="15" /></div>
                  <div class="line-bubble">
                    <small>回声接线员 · 正在追问 <span>{{ interview.questionId === 'LOCATION' ? '去哪儿' : interview.questionId === 'DETAIL' ? '是什么' : interview.questionId === 'SAFETY' ? '安全吗' : '急不急' }}</span></small>
                    <p>{{ interview.question }}</p>
                  </div>
                </div>
                <p class="interview-why"><MessageCircleQuestion :size="14" /><span>{{ interview.why }}</span></p>
                <div v-if="interview.quickReplies && interview.quickReplies.length" class="interview-quick">
                  <button v-for="reply in interview.quickReplies" :key="reply" type="button" :disabled="interviewLoading" @click="submitInterviewAnswer(reply)">{{ reply }}</button>
                </div>
                <div class="interview-reply-row">
                  <label class="interview-input-wrap">
                    <CornerDownRight :size="16" />
                    <input v-model="interviewAnswer" type="text" maxlength="300" :placeholder="interview.placeholder || '用一句话回答接线员…'" :disabled="interviewLoading" aria-label="回答回声接线员" @keyup.enter="submitInterviewAnswer()" />
                  </label>
                  <button type="button" class="btn btn-primary interview-send" :disabled="interviewLoading || !interviewAnswer.trim()" @click="submitInterviewAnswer()">
                    <LoaderCircle v-if="interviewLoading" :size="16" class="spin" /><Send v-else :size="15" />{{ interviewLoading ? '整理中…' : '发送回答' }}
                  </button>
                </div>
                <div class="interview-helper-row">
                  <span v-if="interviewLoading" class="interview-typing"><i></i><i></i><i></i> 正在把补充并入初稿重新分诊…</span>
                  <span v-else>点击一条快捷回答即可发送；回答越具体，初稿越完整。</span>
                  <button type="button" class="interview-skip" :disabled="interviewLoading" @click="skipInterviewQuestion">暂时跳过，稍后手动填写</button>
                </div>
              </div>

              <div v-else class="interview-done">
                <div class="interview-done-icon"><CheckCircle2 :size="19" /></div>
                <div><strong>{{ interview.closing }}</strong><p v-if="interviewTurns.length">已采纳 {{ interviewTurns.length }} 次补充 · 原话与回答已合并重新识别，标题、地点、类型、紧急程度按最新线索更新。</p><p v-else>没有为了追问而追问：线索足够时，接线员会直接放行。</p></div>
              </div>
            </template>
            <p class="interview-disclaimer"><Info :size="12" />接线员是可解释的规则追问，不调用大模型自由生成；只提出缺失线索，不会自动提交工单，所有字段仍可在下方修改。</p>
          </section>

          <div class="evidence-box">
            <div class="confidence-head">
              <span>信息完整度 <strong>{{ draft.confidence }}%</strong></span>
              <span class="engine-name">{{ currentEngineMeta }}</span>
            </div>
            <div class="confidence-track" aria-hidden="true"><span :style="{ width: `${draft.confidence}%` }"></span></div>
            <ul class="signal-list">
              <li v-for="signal in draft.signals" :key="signal"><span class="signal-dot"></span>{{ signal }}</li>
            </ul>
            <details v-if="draft.transcript" class="transcript-details">
              <summary>查看原始{{ draft.voiceId ? '语音转写' : '输入文本' }}</summary>
              <p>{{ draft.transcript }}</p>
            </details>
            <p class="confidence-note">信息完整度由规则计算，仅表示必填线索的完整程度，不代表识别准确率。</p>
          </div>

          <!-- v1.2 回声站：把“可能重复”变成一次有选择的共鸣 -->
          <section v-if="similarCandidates.length" class="resonance-gate" aria-label="回声共鸣邀请">
            <div class="gate-glow" aria-hidden="true"></div>
            <div class="gate-head">
              <div class="gate-rings" aria-hidden="true"><i></i><i></i><i></i><span><RadioTower :size="24" :stroke-width="1.7" /></span></div>
              <div class="gate-copy">
                <p class="gate-kicker">回声站 · 先别急着再报一次</p>
                <h3>这件事，可能已经有人替你开了头。</h3>
                <p>如果正是同一处问题，不用再建一张重复票。补一句话、带上这段原声，让调度员听见「我也遇到了」。</p>
              </div>
            </div>
            <article v-for="candidate in similarCandidates" :key="candidate.id" class="candidate-echo" :class="{ mine: candidate.reporterId === auth.user?.id }">
              <div class="candidate-top">
                <div class="candidate-idline">
                  <span class="candidate-no">{{ candidate.ticketNo }}</span>
                  <span class="candidate-state">{{ STATUS_META[candidate.status]?.label }}</span>
                </div>
                <span class="candidate-voice-count"><Waves :size="13" />{{ candidate.echoCount + candidate.resonanceCount }} 声回响已在场</span>
              </div>
              <h4>{{ candidate.title }}</h4>
              <p class="candidate-desc">{{ candidate.description }}</p>
              <div class="candidate-meta">
                <span>{{ candidate.reporterName }} 已报修</span>
                <span>{{ formatDateTime(candidate.createdAt) }} 提交</span>
                <span v-if="candidate.echoCount > 0">已聚合 {{ candidate.echoCount }} 张回声票</span>
                <span v-if="candidate.resonanceCount > 0">已有 {{ candidate.resonanceCount }} 声共鸣</span>
              </div>
              <template v-if="candidate.reporterId === auth.user?.id">
                <div class="mine-echo-note">
                  <Info :size="15" />
                  <span>这张工单是你此前提交的。可以回去继续跟进，也可以在下方补充新的现场情况另行提交。</span>
                </div>
                <div class="resonance-actions">
                  <router-link :to="`/tickets/${candidate.id}`" class="btn btn-secondary btn-sm">查看我报过的这张工单 <ArrowRight :size="14" /></router-link>
                  <button type="button" class="btn btn-ghost btn-sm" @click="moveToDraftForm">仍要补充并单独提交</button>
                </div>
              </template>
              <template v-else>
                <label class="field resonance-note-field">
                  <span class="field-label">补上一句现场情况 <small>可选 · 最多 200 字</small></span>
                  <input v-model="resonanceNotes[candidate.id]" class="input" type="text" maxlength="200" placeholder="例如：我也在图书馆三楼看到地面积水，下午上课的同学都在绕行。" :disabled="resonatingId === candidate.id" />
                </label>
                <p class="voice-contrib" :class="{ 'text-only': !draft.voiceId }">
                  <AudioWaveform v-if="draft.voiceId" :size="15" />
                  <RadioTower v-else :size="15" />
                  <span v-if="draft.voiceId">把这段 {{ formatDurationMs(draft.durationMs) }} 的报修原声一起汇入主工单，<strong>不新建工单</strong>。</span>
                  <span v-else>只把名字与这句补充汇入已有报修，<strong>不新建工单</strong>。</span>
                </p>
                <p v-if="resonanceError" class="form-error resonance-error" role="alert"><CircleAlert :size="15" />{{ resonanceError }}</p>
                <div class="resonance-actions">
                  <button type="button" class="btn btn-primary resonance-btn" :disabled="Boolean(resonatingId)" @click="resonateToCandidate(candidate)">
                    <LoaderCircle v-if="resonatingId === candidate.id" :size="17" class="spin" />
                    <RadioTower v-else :size="17" />
                    {{ resonatingId === candidate.id ? '正在把声音汇入…' : '我也遇到了 · 汇入这声' }}
                  </button>
                  <button type="button" class="btn btn-secondary btn-sm" :disabled="Boolean(resonatingId)" @click="moveToDraftForm">
                    <PenLine :size="14" />仍要单独提交新工单
                  </button>
                </div>
              </template>
            </article>
          </section>

          <div v-if="draft.duplicateHint && !similarCandidates.length" class="inline-alert duplicate-alert">
            <Info :size="18" :stroke-width="1.9" />
            <div><strong>相似工单提示</strong><p>{{ draft.duplicateHint }}</p></div>
          </div>

          <div v-if="careTip" class="inline-alert care-alert">
            <ShieldAlert :size="19" :stroke-width="1.9" />
            <div><strong>现场安全提示</strong><p>{{ careTip }}</p></div>
          </div>

          <form class="draft-form" novalidate @submit.prevent="submitTicket">
            <label class="field">
              <span class="field-label">工单标题 <small>可修改</small></span>
              <input v-model="form.title" class="input" :class="{ 'has-error': fieldErrors.title }" type="text" maxlength="120" placeholder="例如：图书馆三楼东侧洗手间 · 给排水故障" />
              <span v-if="fieldErrors.title" class="field-error">{{ fieldErrors.title }}</span>
            </label>

            <div class="two-col">
              <label class="field">
                <span class="field-label">故障类型 <small>可修改</small></span>
                <span class="select-wrap">
                  <select v-model.number="form.categoryId" class="select" :class="{ 'has-error': fieldErrors.categoryId }">
                    <option value="">请选择故障类型</option>
                    <option v-for="cat in categories" :key="cat.id" :value="cat.id">{{ cat.name }}</option>
                  </select>
                  <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="m6 9 6 6 6-6"/></svg>
                </span>
                <span v-if="fieldErrors.categoryId" class="field-error">{{ fieldErrors.categoryId }}</span>
              </label>
              <label class="field">
                <span class="field-label">标准地点 <small>已识别可直接用</small></span>
                <span class="select-wrap">
                  <select v-model.number="form.locationId" class="select" :class="{ 'has-error': fieldErrors.location }" @change="onLocationChange">
                    <option value="">未选择标准地点</option>
                    <optgroup v-for="group in locationGroups" :key="group.building" :label="group.building">
                      <option v-for="loc in group.items" :key="loc.id" :value="loc.id">{{ loc.fullName }}</option>
                    </optgroup>
                  </select>
                  <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="m6 9 6 6 6-6"/></svg>
                </span>
                <span v-if="fieldErrors.location && form.locationId" class="field-error">{{ fieldErrors.location }}</span>
              </label>
            </div>
            <label v-if="!form.locationId" class="field location-text-field">
              <span class="field-label">具体位置说明 <small>未匹配到标准地点时请填写</small></span>
              <input v-model="form.locationText" class="input" :class="{ 'has-error': fieldErrors.location }" type="text" maxlength="150" placeholder="例如：图书馆三楼东侧洗手间" @input="fieldErrors.location = ''" />
              <span v-if="fieldErrors.location" class="field-error">{{ fieldErrors.location }}</span>
            </label>

            <div class="field">
              <span class="field-label">紧急程度 <small>可修改</small></span>
              <div class="urgency-options" role="radiogroup" aria-label="紧急程度">
                <button
                  v-for="option in urgencyOptions"
                  :key="option.value"
                  type="button"
                  role="radio"
                  class="urgency-option"
                  :class="[`u-${option.tone}`, { active: form.urgency === option.value }]"
                  :aria-checked="form.urgency === option.value"
                  @click="form.urgency = option.value"
                >
                  <span class="u-dot"></span>
                  <span class="u-copy"><strong>{{ option.label }}</strong><small>{{ option.hint }}</small></span>
                </button>
              </div>
              <span v-if="fieldErrors.urgency" class="field-error">{{ fieldErrors.urgency }}</span>
            </div>

            <button type="button" class="safety-toggle" :class="{ on: form.safetyFlag }" role="switch" :aria-checked="form.safetyFlag" @click="toggleSafety">
              <span class="switch-track"><span class="switch-thumb"></span></span>
              <span class="safety-text">
                <strong>现场存在安全风险</strong>
                <small>如漏电、积水滑倒、冒烟、破损脱落等，将作为高危提示提交</small>
              </span>
              <ShieldAlert :size="19" :stroke-width="1.8" />
            </button>

            <label class="field">
              <span class="field-label">现场描述 <small>{{ form.description.length }} / 2000</small></span>
              <textarea v-model="form.description" class="textarea" :class="{ 'has-error': fieldErrors.description }" rows="4" maxlength="2000"></textarea>
              <span v-if="fieldErrors.description" class="field-error">{{ fieldErrors.description }}</span>
            </label>

            <p v-if="formError" class="form-error" role="alert"><CircleAlert :size="16" />{{ formError }}</p>

            <div class="submit-row">
              <button type="submit" class="btn btn-primary btn-lg submit-ticket" :disabled="submitting">
                <LoaderCircle v-if="submitting" :size="18" class="spin" />
                <Send v-else :size="17" />
                {{ submitting ? '正在提交…' : '确认并提交工单' }}
              </button>
              <p>提交后进入调度队列，可在“我的报修”中查看每一步进展。</p>
            </div>
          </form>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.report-page {
  max-width: 1400px;
}

.meta-error {
  margin-bottom: 16px;
}

.report-grid {
  display: grid;
  grid-template-columns: minmax(360px, 430px) minmax(0, 1fr);
  gap: 22px;
  align-items: start;
}

.capture-panel {
  position: sticky;
  top: 24px;
  overflow: hidden;
}

.mode-tabs {
  display: grid;
  grid-template-columns: 1fr 1fr;
  background: #f6f1e6;
  border-bottom: 1px solid var(--line);
}

.mode-tab {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  height: 50px;
  color: var(--muted);
  font-size: 14px;
  font-weight: 650;
  position: relative;
  transition: color 0.16s, background-color 0.16s;
}

.mode-tab:hover:not(:disabled) {
  color: var(--ink);
}

.mode-tab.active {
  background: var(--surface);
  color: var(--green-deep);
}

.mode-tab.active::after {
  content: "";
  position: absolute;
  bottom: -1px;
  left: 30%;
  right: 30%;
  height: 2px;
  background: var(--amber);
  border-radius: 3px 3px 0 0;
}

.mode-tab:disabled {
  opacity: 0.7;
}

.voice-zone {
  padding: 32px 28px 22px;
  display: flex;
  flex-direction: column;
  align-items: center;
}

.mic-stage {
  position: relative;
  width: 156px;
  height: 156px;
  display: grid;
  place-items: center;
  margin-top: 3px;
}

.mic-ring {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}

.ring-one {
  inset: 0;
  background: #f7edda;
  border: 1px solid #eedfc1;
}

.ring-two {
  inset: 16px;
  background: #fbf4e7;
  border: 1px solid #f0e1c8;
}

.mic-button {
  position: relative;
  z-index: 2;
  width: 98px;
  height: 98px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  color: #fff8ea;
  background: var(--green-deep);
  border: 5px solid #fffdf8;
  box-shadow: 0 0 0 1px #e6d8bd, 0 11px 26px rgba(31, 82, 67, 0.22);
  transition: background-color 0.2s, box-shadow 0.2s, translate 0.15s;
}

.mic-button:hover:not(:disabled) {
  background: var(--green-dark);
  box-shadow: 0 0 0 1px #e6d8bd, 0 14px 30px rgba(31, 82, 67, 0.28);
}

.mic-button:active:not(:disabled) {
  translate: 0 1px;
}

.mic-button.recording {
  background: var(--red);
  color: #fff8ef;
  box-shadow: 0 0 0 1px #efc5b8, 0 10px 25px rgba(182, 75, 50, 0.25);
}

.mic-stage.recording .ring-one {
  background: #fae8e0;
  border-color: #f1cfc2;
  animation: listen-pulse 1.8s ease-out infinite;
}

.mic-stage.recording .ring-two {
  background: #fcefe9;
  border-color: #f3d3c7;
}

@keyframes listen-pulse {
  0% { box-shadow: 0 0 0 0 rgba(182, 75, 50, 0.18); }
  70% { box-shadow: 0 0 0 15px rgba(182, 75, 50, 0); }
  100% { box-shadow: 0 0 0 0 rgba(182, 75, 50, 0); }
}

.mic-copy {
  text-align: center;
  margin-top: 14px;
}

.mic-copy h2 {
  font-family: var(--font-serif);
  font-size: 21px;
  line-height: 1.4;
  font-weight: 700;
  color: var(--ink);
}

.mic-copy p {
  margin-top: 6px;
  color: var(--muted);
  font-size: 12.5px;
  line-height: 1.8;
  max-width: 310px;
}

.mic-copy .record-timer {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: var(--red-deep);
  font-size: 19px;
  font-weight: 680;
  font-variant-numeric: tabular-nums;
  margin-top: 7px;
}

.record-timer span {
  font-size: 11.5px;
  color: var(--muted);
  font-weight: 500;
}

.recorder-error {
  margin-top: 16px;
  width: 100%;
}

.upload-zone {
  width: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  margin-top: 23px;
}

.or-line {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  color: var(--muted-light);
  font-size: 11.5px;
}

.or-line::before,
.or-line::after {
  content: "";
  flex: 1;
  height: 1px;
  background: var(--line);
}

.upload-btn {
  margin-top: 14px;
  min-height: 38px;
  font-size: 13px;
}

.upload-note {
  margin-top: 9px;
  text-align: center;
  font-size: 10.5px;
  color: var(--muted-light);
  line-height: 1.7;
}

.selected-file,
.voice-ready {
  width: 100%;
  margin-top: 19px;
  padding: 14px;
  border-radius: 13px;
  background: #faf6ec;
  border: 1px solid #e9dfcc;
}

.file-song {
  display: flex;
  align-items: center;
  gap: 10px;
}

.file-icon {
  width: 39px;
  height: 39px;
  flex-shrink: 0;
  display: grid;
  place-items: center;
  border-radius: 10px;
  background: #f0e4cd;
  color: var(--amber-deep);
}

.file-info {
  display: flex;
  flex-direction: column;
  min-width: 0;
  flex: 1;
  line-height: 1.5;
}

.file-info strong {
  font-size: 13px;
  font-weight: 650;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.file-info span {
  font-size: 11px;
  color: var(--muted-light);
}

.local-audio {
  display: block;
  width: 100%;
  height: 35px;
  margin-top: 10px;
}

.analyze-btn {
  width: 100%;
  margin-top: 12px;
}

.ready-caption {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--green);
  font-size: 12.5px;
  font-weight: 650;
  margin-bottom: 9px;
}

.ready-reset {
  display: flex;
  margin: 7px auto 0;
  font-size: 12px;
  min-height: 30px;
}

.local-note {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  width: 100%;
  margin-top: 24px;
  padding-top: 15px;
  border-top: 1px solid var(--line);
  color: var(--muted-light);
  font-size: 11px;
  line-height: 1.65;
}

.local-note svg {
  flex-shrink: 0;
  margin-top: 2px;
}

.text-zone {
  padding: 28px 28px 26px;
}

.text-intro {
  display: flex;
  align-items: center;
  gap: 11px;
  margin-bottom: 20px;
}

.text-icon {
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: 11px;
  background: var(--green-soft);
  color: var(--green);
  flex-shrink: 0;
}

.text-intro h2 {
  font-family: var(--font-serif);
  font-size: 19px;
  line-height: 1.4;
  color: var(--ink);
}

.text-intro p {
  font-size: 12px;
  color: var(--muted);
  margin-top: 2px;
}

.text-area {
  min-height: 206px;
  font-size: 14px;
  background: #fffefb;
}

.text-analyze {
  width: 100%;
  margin-top: 15px;
}

.text-reset {
  display: flex;
  margin: 10px auto 0;
}

.sample-phrase {
  margin-top: 22px;
  padding: 14px 15px;
  border-radius: 12px;
  background: #faf5eb;
  border: 1px solid #ece2cf;
}

.sample-phrase span {
  display: block;
  font-size: 11px;
  font-weight: 650;
  color: var(--amber-deep);
  margin-bottom: 5px;
}

.sample-phrase p {
  font-family: var(--font-serif);
  font-size: 14px;
  line-height: 1.85;
  color: #46544e;
  font-weight: 600;
}

.draft-panel {
  min-height: 590px;
  overflow: hidden;
}

.draft-placeholder,
.analysis-state,
.analysis-error-state,
.submit-success {
  min-height: 590px;
  padding: 58px 46px 50px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
}

.placeholder-emblem {
  position: relative;
  width: 156px;
  height: 156px;
  display: grid;
  place-items: center;
  margin-bottom: 28px;
}

.emblem-ring {
  position: absolute;
  border-radius: 50%;
  border: 1px solid #e7dcc6;
}

.emblem-ring.r1 {
  inset: 0;
  background: #fbf6ec;
}

.emblem-ring.r2 {
  inset: 23px;
  border-style: dashed;
  border-color: #d8c5a4;
}

.emblem-core {
  position: relative;
  z-index: 1;
  width: 72px;
  height: 72px;
  display: grid;
  place-items: center;
  border-radius: 21px;
  color: var(--green);
  background: var(--surface);
  border: 1px solid #dfd2bb;
  box-shadow: 0 8px 22px rgba(77, 60, 30, 0.1);
}

.draft-placeholder h2,
.analysis-state h2,
.analysis-error-state h2,
.submit-success h2 {
  font-family: var(--font-serif);
  font-size: 26px;
  font-weight: 700;
  line-height: 1.4;
  color: var(--ink);
}

.placeholder-lead {
  margin-top: 11px;
  font-size: 13px;
  color: var(--muted);
}

.guidance-list {
  width: min(100%, 388px);
  margin-top: 19px;
  padding: 5px 20px;
  text-align: left;
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}

.guidance-list li {
  display: flex;
  align-items: flex-start;
  gap: 13px;
  padding: 12px 0;
}

.guidance-list li + li {
  border-top: 1px dashed #e9e0d1;
}

.guidance-list li > span {
  flex-shrink: 0;
  width: 42px;
  height: 26px;
  display: grid;
  place-items: center;
  border-radius: 6px;
  background: #f3ecdf;
  color: #766443;
  font-size: 11.5px;
  font-weight: 650;
  margin-top: 1px;
}

.guidance-list strong {
  font-size: 13px;
  font-weight: 650;
  color: var(--ink-soft);
}

.guidance-list p {
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--muted-light);
  line-height: 1.65;
}

.placeholder-foot {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 24px;
  color: var(--muted-light);
  font-size: 11.5px;
}

.analysis-orbit {
  position: relative;
  width: 100px;
  height: 100px;
  display: grid;
  place-items: center;
  margin-bottom: 23px;
}

.orbit-ring {
  position: absolute;
  inset: 0;
  border-radius: 50%;
  border: 1px solid #e7d9bf;
  box-shadow: inset 0 0 0 15px #fbf5e9;
}

.orbit-icon {
  position: relative;
  color: var(--amber-deep);
}

.analysis-state p,
.analysis-error-state p {
  margin-top: 12px;
  max-width: 430px;
  font-size: 13px;
  color: var(--muted);
  line-height: 1.85;
}

.analysis-steps {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  justify-content: center;
  gap: 8px;
  margin-top: 26px;
  font-size: 11.5px;
  color: var(--muted-light);
}

.analysis-steps span.on {
  color: var(--green);
  font-weight: 650;
}

.analysis-steps i {
  width: 19px;
  height: 1px;
  background: #d7cbb8;
}

.analysis-error-state .error-mark,
.submit-success .success-mark {
  width: 78px;
  height: 78px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  margin-bottom: 21px;
}

.analysis-error-state .error-mark {
  background: var(--red-soft);
  color: var(--red);
  border: 1px solid #efc9bc;
}

.error-actions,
.success-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
  margin-top: 24px;
}

.submit-success {
  justify-content: center;
}

.submit-success .success-mark {
  background: var(--green-soft);
  color: var(--green);
  border: 1px solid #c9dfd4;
  margin-bottom: 16px;
}

.success-kicker {
  color: var(--green);
  font-size: 12.5px;
  font-weight: 700;
  letter-spacing: 0.12em;
  margin-bottom: 7px;
}

.success-desc {
  margin-top: 12px;
  max-width: 480px;
  color: var(--muted);
  font-size: 13px;
  line-height: 1.85;
}

.success-ticket {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 1px;
  width: min(100%, 470px);
  margin-top: 24px;
  text-align: left;
  background: var(--line);
  border: 1px solid var(--line);
  border-radius: 12px;
  overflow: hidden;
}

.success-ticket > div {
  padding: 12px 15px;
  background: #fbf7ee;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.success-ticket .wide {
  grid-column: 1 / -1;
}

.success-ticket span {
  font-size: 11px;
  color: var(--muted-light);
}

.success-ticket strong {
  font-size: 13.5px;
  font-weight: 680;
  color: var(--ink);
  line-height: 1.55;
}

.success-actions {
  margin-top: 26px;
}

.draft-ready {
  padding: 26px 28px 30px;
}

.draft-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.draft-kicker {
  display: flex;
  align-items: center;
  gap: 5px;
  color: var(--amber-deep);
  font-size: 12px;
  font-weight: 650;
  letter-spacing: 0.04em;
  margin-bottom: 3px;
}

.draft-head h2 {
  font-family: var(--font-serif);
  font-size: 25px;
  font-weight: 700;
  line-height: 1.4;
  color: var(--ink);
}

.review-badge {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  height: 28px;
  padding: 0 10px;
  margin-top: 4px;
  border-radius: 7px;
  font-size: 11.5px;
  font-weight: 650;
  color: var(--green);
  background: var(--green-soft);
  border: 1px solid #d0e2d8;
}

.review-badge.manual {
  color: var(--amber-deep);
  background: var(--amber-soft);
  border-color: #efd9b0;
}

.evidence-box {
  margin-top: 17px;
  padding: 14px 15px 12px;
  background: #faf7ef;
  border: 1px solid #ebe2d1;
  border-radius: 12px;
}

.confidence-head {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  gap: 10px;
  color: var(--muted);
  font-size: 12px;
}

.confidence-head strong {
  color: var(--ink-soft);
  font-weight: 700;
  margin-left: 3px;
  font-variant-numeric: tabular-nums;
}

.engine-name {
  color: var(--muted-light);
  font-size: 11px;
  text-align: right;
}

.confidence-track {
  height: 5px;
  border-radius: 5px;
  background: #e8decd;
  overflow: hidden;
  margin-top: 7px;
}

.confidence-track span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: var(--green-bright);
  transition: width 0.45s var(--ease);
}

.signal-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin-top: 10px;
}

.signal-list li {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  color: #50625b;
  font-size: 12px;
  line-height: 1.7;
}

.signal-dot {
  flex-shrink: 0;
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: #819b8e;
  margin-top: 7px;
}

.transcript-details {
  margin-top: 8px;
  border-top: 1px dashed #e0d6c3;
  padding-top: 8px;
}

.transcript-details summary {
  cursor: pointer;
  font-size: 11.5px;
  color: var(--muted);
  font-weight: 600;
  list-style-position: inside;
}

.transcript-details p {
  margin-top: 7px;
  padding: 9px 10px;
  border-left: 2px solid #d4b783;
  background: rgba(255, 253, 248, 0.7);
  border-radius: 0 6px 6px 0;
  color: var(--ink-soft);
  font-family: var(--font-serif);
  font-size: 12.5px;
  line-height: 1.8;
  text-align: left;
}

.confidence-note {
  margin-top: 8px;
  color: #9a978c;
  font-size: 10.5px;
  line-height: 1.6;
}

.inline-alert {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  padding: 11px 12px;
  border-radius: 10px;
  margin-top: 12px;
  font-size: 12px;
  line-height: 1.7;
}

.inline-alert > svg {
  flex-shrink: 0;
  margin-top: 2px;
}

.inline-alert strong {
  display: block;
  font-weight: 680;
  font-size: 12.5px;
}

.inline-alert p {
  margin-top: 1px;
}

.duplicate-alert {
  background: #f6efe0;
  border: 1px solid #e9d9bc;
  color: #745a33;
}

.care-alert {
  background: #fbede0;
  border: 1px solid #f0d1b5;
  color: #88451d;
}

.draft-form {
  display: flex;
  flex-direction: column;
  gap: 15px;
  margin-top: 19px;
}

.two-col {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.field-error {
  color: var(--red-deep);
  font-size: 11.5px;
  line-height: 1.5;
}

.urgency-options {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 7px;
}

.urgency-option {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  padding: 9px 9px 8px;
  background: var(--surface);
  border: 1px solid var(--line-strong);
  border-radius: 10px;
  text-align: left;
  transition: border-color 0.15s, background-color 0.15s, box-shadow 0.15s;
}

.urgency-option:hover {
  border-color: #b7aa93;
}

.urgency-option.active {
  background: var(--green-wash);
  border-color: var(--green);
  box-shadow: 0 0 0 2px rgba(30, 89, 73, 0.09);
}

.u-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  flex-shrink: 0;
  margin-top: 6px;
  background: #909990;
}

.urgency-option.u-normal .u-dot { background: #2b7e68; }
.urgency-option.u-high .u-dot { background: #d1802f; }
.urgency-option.u-critical .u-dot { background: var(--red); border-radius: 2px; rotate: 45deg; }

.u-copy {
  display: flex;
  flex-direction: column;
  line-height: 1.45;
  min-width: 0;
}

.u-copy strong {
  font-size: 12.5px;
  font-weight: 680;
  color: var(--ink-soft);
}

.u-copy small {
  font-size: 10px;
  color: var(--muted-light);
  white-space: nowrap;
}

.urgency-option.active.u-low .u-copy strong { color: var(--muted); }
.urgency-option.active.u-normal .u-copy strong { color: var(--green); }
.urgency-option.active.u-high .u-copy strong { color: #a45b1d; }
.urgency-option.active.u-critical .u-copy strong { color: var(--red-deep); }

.safety-toggle {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 11px 12px;
  text-align: left;
  border: 1px solid var(--line);
  border-radius: 11px;
  background: #fbf7ee;
  transition: border-color 0.16s, background-color 0.16s;
}

.safety-toggle:hover {
  border-color: #d0bfa4;
}

.safety-toggle.on {
  border-color: #e5bca4;
  background: #fcf0e6;
}

.switch-track {
  width: 36px;
  height: 21px;
  flex-shrink: 0;
  border-radius: 20px;
  background: #cfc8b9;
  padding: 3px;
  transition: background-color 0.18s;
}

.switch-thumb {
  display: block;
  width: 15px;
  height: 15px;
  border-radius: 50%;
  background: #fffdf8;
  box-shadow: 0 1px 3px rgba(45, 33, 10, 0.2);
  transition: translate 0.18s var(--ease);
}

.safety-toggle.on .switch-track {
  background: var(--red);
}

.safety-toggle.on .switch-thumb {
  translate: 15px 0;
}

.safety-text {
  flex: 1;
  display: flex;
  flex-direction: column;
  line-height: 1.5;
  gap: 1px;
}

.safety-text strong {
  font-size: 12.5px;
  font-weight: 650;
  color: var(--ink-soft);
}

.safety-text small {
  font-size: 10.5px;
  color: var(--muted);
}

.safety-toggle > svg {
  color: #998a72;
  flex-shrink: 0;
}

.safety-toggle.on > svg {
  color: var(--red);
}

.submit-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 13px;
  margin-top: 3px;
}

.submit-ticket {
  min-width: 208px;
}

.submit-row p {
  flex: 1;
  min-width: 180px;
  color: var(--muted-light);
  font-size: 11.5px;
  line-height: 1.7;
}

@media (max-width: 1180px) {
  .report-grid {
    grid-template-columns: minmax(340px, 390px) minmax(0, 1fr);
    gap: 16px;
  }
  .draft-ready {
    padding: 23px 22px 26px;
  }
  .capture-panel {
    top: 16px;
  }
  .voice-zone {
    padding-left: 22px;
    padding-right: 22px;
  }
}

@media (max-width: 980px) {
  .report-grid {
    grid-template-columns: 1fr;
  }
  .capture-panel {
    position: static;
  }
  .voice-zone {
    padding-bottom: 24px;
  }
  .draft-panel {
    min-height: 0;
  }
  .draft-placeholder, .analysis-state, .analysis-error-state, .submit-success {
    min-height: 460px;
  }
}

@media (max-width: 600px) {
  .voice-zone, .text-zone {
    padding-left: 17px;
    padding-right: 17px;
  }
  .draft-ready {
    padding: 20px 16px 23px;
  }
  .two-col {
    grid-template-columns: 1fr;
  }
  .urgency-options {
    grid-template-columns: repeat(2, 1fr);
  }
  .draft-head {
    gap: 8px;
  }
  .draft-head h2 {
    font-size: 22px;
  }
  .draft-placeholder, .analysis-state, .analysis-error-state, .submit-success {
    padding-left: 20px;
    padding-right: 20px;
  }
  .confidence-head {
    flex-direction: column;
    gap: 2px;
  }
  .success-actions .btn {
    width: 100%;
  }
  .report-page .page-actions {
    display: none;
  }
}
/* ==================== v1.2 回声共鸣 · 让重复上报变成一声作证 ==================== */
.resonance-gate {
  position: relative;
  overflow: hidden;
  margin: 0 0 16px;
  padding: 19px 20px 18px;
  color: #f8f1df;
  border-radius: 18px;
  border: 1px solid #2e5b4f;
  background:
    radial-gradient(circle at 94% 8%, rgba(240, 174, 91, 0.30), transparent 31%),
    radial-gradient(circle at 4% 100%, rgba(122, 184, 160, 0.16), transparent 38%),
    linear-gradient(135deg, #19483c 0%, #123a31 58%, #0e2e28 100%);
  box-shadow: 0 13px 30px rgba(17, 51, 43, 0.14);
}

.gate-glow {
  position: absolute;
  inset: 0;
  pointer-events: none;
  opacity: 0.35;
  background-image: radial-gradient(rgba(247, 211, 152, 0.32) 0.7px, transparent 0.8px);
  background-size: 13px 13px;
  mask-image: linear-gradient(100deg, transparent 25%, #000 100%);
}

.gate-head {
  position: relative;
  display: flex;
  align-items: center;
  gap: 15px;
}

.gate-rings {
  position: relative;
  flex-shrink: 0;
  width: 65px;
  height: 65px;
  display: grid;
  place-items: center;
}

.gate-rings i {
  position: absolute;
  border-radius: 50%;
  border: 1px solid rgba(245, 188, 111, 0.58);
  animation: gatePulse 3.6s ease-out infinite;
}

.gate-rings i:nth-child(1) { inset: 18px; animation-delay: 0s; background: #d98a3f; border-color: #e7aa68; }
.gate-rings i:nth-child(2) { inset: 8px; animation-delay: 0.8s; }
.gate-rings i:nth-child(3) { inset: 0; animation-delay: 1.6s; opacity: 0.55; }

.gate-rings span {
  position: relative;
  z-index: 1;
  color: #173f35;
  display: grid;
  place-items: center;
}

@keyframes gatePulse {
  0% { transform: scale(0.72); opacity: 0.9; }
  70% { transform: scale(1.16); opacity: 0.35; }
  100% { transform: scale(1.24); opacity: 0; }
}

.gate-copy { position: relative; min-width: 0; }

.gate-kicker {
  display: flex;
  align-items: center;
  gap: 5px;
  margin-bottom: 4px;
  color: #f4c27c;
  font-size: 10.5px;
  font-weight: 700;
  letter-spacing: 0.09em;
}

.gate-copy h3 {
  color: #fff8e8;
  font-family: var(--font-serif);
  font-size: 20px;
  font-weight: 700;
  line-height: 1.45;
  letter-spacing: -0.01em;
}

.gate-copy > p:last-child {
  margin-top: 4px;
  color: #c5d5c8;
  font-size: 12px;
  line-height: 1.75;
}

.candidate-echo {
  position: relative;
  margin-top: 15px;
  padding: 13px 14px 14px;
  color: var(--ink);
  background: #fffcf5;
  border: 1px solid rgba(241, 214, 167, 0.68);
  border-radius: 13px;
  box-shadow: 0 8px 24px rgba(4, 24, 20, 0.13);
}

.candidate-echo.mine {
  background: #f7faf5;
  border-color: #c7dbcf;
}

.candidate-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.candidate-idline {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
}

.candidate-no {
  color: #895015;
  font-family: "SFMono-Regular", Consolas, "Liberation Mono", monospace;
  font-size: 10.5px;
  font-weight: 700;
  letter-spacing: 0.01em;
}

.candidate-state {
  color: #2c6b58;
  background: #e3f0e9;
  border-radius: 4px;
  padding: 1px 5px;
  font-size: 10px;
  font-weight: 650;
  white-space: nowrap;
}

.candidate-voice-count {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: #8a5a28;
  font-size: 10.5px;
  font-weight: 600;
  white-space: nowrap;
}

.candidate-echo h4 {
  margin-top: 7px;
  color: #1c3a31;
  font-size: 14.5px;
  line-height: 1.5;
  font-weight: 700;
}

.candidate-desc {
  margin-top: 4px;
  color: #5e6a62;
  font-size: 12px;
  line-height: 1.72;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.candidate-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 3px 11px;
  margin-top: 6px;
  color: #8a8c80;
  font-size: 10.5px;
}

.candidate-meta span + span::before {
  content: "·";
  margin-right: 9px;
  color: #b7aa93;
}

.resonance-note-field { margin-top: 11px; }
.resonance-note-field .field-label { color: #664e30; }

.voice-contrib {
  display: flex;
  align-items: center;
  gap: 5px;
  margin-top: 8px;
  color: #795326;
  font-size: 11px;
  line-height: 1.65;
}

.voice-contrib svg { flex-shrink: 0; }
.voice-contrib strong { color: #1e5949; font-weight: 700; }
.voice-contrib.text-only { color: #597367; }

.resonance-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 7px;
  margin-top: 11px;
}

.resonance-actions .btn {
  min-height: 35px;
  height: auto;
  padding-top: 6px;
  padding-bottom: 6px;
  line-height: 1.35;
  white-space: normal;
}

.resonance-btn {
  flex: 1 1 190px;
  color: #1b312a;
  background: linear-gradient(180deg, #f2bf78, #e3a253);
  border: 1px solid #d79545;
  font-weight: 700;
  box-shadow: 0 5px 12px rgba(180, 111, 39, 0.19);
}

.resonance-btn:hover:not(:disabled) {
  background: linear-gradient(180deg, #f6c987, #e7a959);
  transform: translateY(-1px);
}

.mine-echo-note {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  margin-top: 10px;
  padding: 8px 10px;
  color: #376253;
  background: #edf5ef;
  border: 1px solid #d7e6db;
  border-radius: 9px;
  font-size: 11.5px;
  line-height: 1.7;
}

.mine-echo-note svg { flex-shrink: 0; margin-top: 3px; }
.resonance-error { margin-top: 7px; }

.resonance-success {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  padding: 14px 12px 8px;
  animation: resonanceArrive 0.55s var(--ease) both;
}

@keyframes resonanceArrive {
  from { opacity: 0; transform: translateY(8px); }
  to { opacity: 1; transform: translateY(0); }
}

.resonance-success-mark {
  position: relative;
  width: 112px;
  height: 112px;
  display: grid;
  place-items: center;
  margin-bottom: 8px;
}

.resonance-success-mark i {
  position: absolute;
  border: 1px solid #dc9b4d;
  border-radius: 50%;
  opacity: 0.55;
}

.resonance-success-mark i:nth-child(1) { inset: 24px; background: #fff7e8; }
.resonance-success-mark i:nth-child(2) { inset: 11px; opacity: 0.34; }
.resonance-success-mark i:nth-child(3) { inset: 0; opacity: 0.18; }

.resonance-success-mark span {
  position: relative;
  z-index: 1;
  width: 60px;
  height: 60px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  color: #fff7e4;
  background: linear-gradient(145deg, #236253, #153f35);
  box-shadow: 0 9px 19px rgba(22, 71, 59, 0.23);
}

.resonance-kicker { color: #a66422; }

.resonance-success h2 {
  color: var(--ink);
  font-family: var(--font-serif);
  font-size: 25px;
  font-weight: 700;
  line-height: 1.52;
  letter-spacing: -0.015em;
}

.resonance-success .success-desc {
  max-width: 470px;
  margin-right: auto;
  margin-left: auto;
  color: #617066;
}

.resonance-success .success-desc strong { color: #875419; font-family: Consolas, monospace; font-size: 0.94em; }

.resonated-quote {
  position: relative;
  width: 100%;
  max-width: 470px;
  margin: 14px auto 0;
  padding: 11px 15px 10px 38px;
  text-align: left;
  color: #5c492d;
  background: #fcf0dc;
  border: 1px solid #f0d6ad;
  border-radius: 11px;
  font-family: var(--font-serif);
  font-size: 14px;
  line-height: 1.75;
}

.resonated-quote svg {
  position: absolute;
  left: 13px;
  top: 13px;
  color: #c7863e;
}

.resonated-quote small {
  display: block;
  margin-top: 2px;
  color: #93734c;
  font-family: var(--font-sans);
  font-size: 10.5px;
  text-align: right;
}

.resonance-ticket { margin-top: 15px; }

.resonance-saved-note {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-top: 11px;
  color: #627e70;
  font-size: 11px;
}

.resonance-success .success-actions { margin-top: 17px; }

@media (max-width: 760px) {
  .resonance-gate { padding: 15px 13px 14px; }
  .gate-head { align-items: flex-start; gap: 8px; }
  .gate-rings { width: 49px; height: 49px; }
  .gate-rings i:nth-child(1) { inset: 13px; }
  .gate-copy h3 { font-size: 18px; }
  .candidate-top { align-items: flex-start; flex-direction: column; gap: 4px; }
  .candidate-desc { -webkit-line-clamp: 3; }
  .resonance-success h2 { font-size: 22px; }
}

@media (prefers-reduced-motion: reduce) {
  .gate-rings i { animation: none; opacity: 0.45; }
  .resonance-success { animation: none; }
}

/* ==================== v1.4 回声接线员 · 可解释的多轮追问 ==================== */
.echo-interview {
  position: relative;
  overflow: hidden;
  margin-bottom: 14px;
  padding: 15px 16px 12px;
  color: #314b40;
  background: linear-gradient(145deg, #f1f8f2 0%, #f9f7ec 100%);
  border: 1px solid #bed8c9;
  border-radius: 16px;
  box-shadow: 0 7px 19px rgba(31, 80, 62, .07);
}
.echo-interview::before {
  content: "";
  position: absolute;
  left: 0; top: 0; bottom: 0;
  width: 3px;
  background: linear-gradient(#26705b, #e0a054);
}
.echo-interview.complete { background: #f6faf4; border-color: #cbdcca; }
.interview-head { display: flex; align-items: center; gap: 10px; }
.interview-bot {
  position: relative;
  flex-shrink: 0;
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  color: #fff5df;
  border-radius: 50%;
  background: linear-gradient(145deg, #2b725e, #123f35);
  box-shadow: 0 6px 12px rgba(24, 76, 61, .19);
}
.interview-bot i { position: absolute; inset: -4px; border: 1px solid #cfa26a; border-radius: 50%; opacity: .55; animation: gatePulse 3.4s ease-out infinite; }
.interview-bot i:nth-child(2) { inset: -9px; opacity: .32; animation-delay: 1.3s; }
.interview-bot svg { position: relative; z-index: 1; }
.interview-heading { flex: 1; min-width: 0; }
.interview-name { display: flex; align-items: center; flex-wrap: wrap; gap: 5px 7px; }
.interview-name strong { color: #1f4b3d; font-family: var(--font-serif); font-size: 17px; font-weight: 700; line-height: 1.3; }
.interview-name span { display: inline-flex; align-items: center; gap: 3px; padding: 1px 5px; color: #885b24; background: #f6e8ce; border-radius: 4px; font-size: 9.5px; font-weight: 650; }
.interview-heading p { margin-top: 2px; color: #728177; font-size: 10.5px; line-height: 1.65; }
.interview-round { flex-shrink: 0; padding: 3px 7px; color: #2e6654; background: #e4f0e7; border-radius: 6px; font-size: 9.5px; font-weight: 650; white-space: nowrap; }
.interview-thinking { display: flex; align-items: center; gap: 8px; padding: 13px 3px 5px; color: #6d8277; font-size: 11.5px; }
.thinking-dots, .interview-typing { display: inline-flex; align-items: center; gap: 3px; }
.thinking-dots i, .interview-typing i { display: inline-block; width: 5px; height: 5px; border-radius: 50%; background: #5a9481; animation: interviewDot 1.2s ease-in-out infinite; }
.thinking-dots i:nth-child(2), .interview-typing i:nth-child(2) { animation-delay: .16s; }
.thinking-dots i:nth-child(3), .interview-typing i:nth-child(3) { animation-delay: .32s; }
@keyframes interviewDot { 0%, 65%, 100% { transform: translateY(0); opacity: .35; } 32% { transform: translateY(-3px); opacity: 1; } }
.interview-error { display: flex; align-items: center; flex-wrap: wrap; gap: 5px; margin-top: 10px; padding: 8px 10px; color: #974f3d; background: #fce9df; border: 1px solid #f0cfbf; border-radius: 8px; font-size: 11px; line-height: 1.65; }
.interview-error button { margin-left: auto; padding: 0; color: #8b5037; border: 0; background: transparent; font-size: 10.5px; font-weight: 650; text-decoration: underline; text-underline-offset: 2px; cursor: pointer; }
.interview-thread { margin-top: 12px; padding-top: 2px; display: flex; flex-direction: column; gap: 7px; }
.interview-line { display: flex; align-items: flex-start; gap: 6px; }
.interview-line.user { justify-content: flex-end; }
.line-mark { flex-shrink: 0; width: 25px; height: 25px; display: grid; place-items: center; color: #2c6a57; background: #dcefe4; border: 1px solid #c7e0d1; border-radius: 8px; margin-top: 2px; }
.line-mark.mine { color: #8a5725; background: #f5e5ca; border-color: #ead3ac; font-family: var(--font-serif); font-size: 13px; font-weight: 700; }
.line-bubble { max-width: 86%; padding: 7px 10px 6px; border-radius: 4px 11px 11px 11px; background: #fffdf7; border: 1px solid #dce8dc; }
.interview-line.user .line-bubble { color: #4d503e; background: #fbf0de; border-color: #eed7b2; border-radius: 11px 4px 11px 11px; }
.line-bubble small { display: block; color: #789080; font-size: 9px; line-height: 1.5; }
.interview-line.user .line-bubble small { color: #a08560; text-align: right; }
.line-bubble small span { margin-left: 3px; padding: 0 4px; color: #805e2b; background: #f0e1c4; border-radius: 3px; font-size: 8.5px; }
.line-bubble p { margin-top: 1px; color: #334c41; font-family: var(--font-serif); font-size: 13px; line-height: 1.7; }
.interview-line.user .line-bubble p { color: #5d4b31; font-family: var(--font-sans); font-size: 12px; }
.interview-current { margin-top: 10px; }
.interview-current .line-bubble { max-width: calc(100% - 34px); background: #fffef9; border-color: #cfe2d4; }
.interview-why { display: flex; align-items: flex-start; gap: 4px; margin: 6px 1px 0 33px; color: #708275; font-size: 10.5px; line-height: 1.65; }
.interview-why svg { flex-shrink: 0; margin-top: 2px; color: #a77944; }
.interview-quick { display: flex; flex-wrap: wrap; gap: 5px; margin: 8px 0 0 33px; }
.interview-quick button { padding: 4px 8px; color: #365f50; border: 1px solid #cbdccc; border-radius: 7px; background: #f7fbf4; font-size: 10.5px; line-height: 1.5; cursor: pointer; text-align: left; transition: background .18s, border-color .18s, transform .18s; }
.interview-quick button:hover:not(:disabled) { background: #eaf4ea; border-color: #a9c9b1; transform: translateY(-1px); }
.interview-quick button:disabled { opacity: .52; cursor: wait; }
.interview-reply-row { display: flex; gap: 6px; align-items: stretch; margin-top: 9px; margin-left: 33px; }
.interview-input-wrap { flex: 1; display: flex; align-items: center; gap: 5px; min-width: 0; padding: 0 9px; color: #9b9a86; background: #fffefa; border: 1px solid #d4dfd0; border-radius: 9px; transition: border-color .2s, box-shadow .2s; }
.interview-input-wrap:focus-within { border-color: #77a895; box-shadow: 0 0 0 3px rgba(74, 137, 114, .1); }
.interview-input-wrap svg { flex-shrink: 0; }
.interview-input-wrap input { width: 100%; height: 36px; min-width: 0; padding: 0; border: 0; outline: none; background: transparent; font: inherit; font-size: 11.5px; color: var(--ink); }
.interview-input-wrap input::placeholder { color: #9fa598; }
.interview-send { flex-shrink: 0; height: 36px; min-height: 36px; padding: 0 10px; font-size: 11px; border-radius: 9px; white-space: nowrap; }
.interview-helper-row { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 3px 9px; margin: 6px 0 0 33px; color: #919583; font-size: 9.5px; line-height: 1.6; }
.interview-typing { color: #467363; font-size: 10px; }
.interview-skip { padding: 0; border: 0; background: transparent; color: #9b8669; font-size: 9.5px; text-decoration: underline; text-underline-offset: 2px; cursor: pointer; }
.interview-skip:disabled { opacity: .45; cursor: default; }
.interview-done { display: flex; align-items: flex-start; gap: 9px; margin-top: 11px; padding: 10px 11px 9px; border-color: #c9dfce; background: #edf7ef; border: 1px solid #c9dfce; border-radius: 10px; }
.interview-done-icon { flex-shrink: 0; width: 29px; height: 29px; display: grid; place-items: center; color: #fffef4; background: #3b806b; border-radius: 50%; }
.interview-done strong { display: block; color: #295a49; font-family: var(--font-serif); font-size: 13.5px; line-height: 1.6; font-weight: 700; }
.interview-done p { margin-top: 2px; color: #668174; font-size: 10px; line-height: 1.65; }
.interview-disclaimer { display: flex; align-items: flex-start; gap: 4px; margin-top: 10px; padding-top: 7px; border-top: 1px dashed #d5e2d3; color: #949885; font-size: 9px; line-height: 1.55; }
.interview-disclaimer svg { flex-shrink: 0; margin-top: 1px; }
@media (max-width: 760px) {
  .echo-interview { padding: 13px 11px 10px; }
  .interview-head { align-items: flex-start; }
  .interview-round { display: none; }
  .interview-quick, .interview-reply-row, .interview-helper-row, .interview-why { margin-left: 0; }
  .interview-reply-row { flex-wrap: wrap; }
  .interview-input-wrap { flex-basis: 100%; }
  .interview-send { width: 100%; }
  .line-bubble { max-width: calc(100% - 32px); }
}
</style>
