<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { Pause, Play, Volume2 } from 'lucide-vue-next'
import { downloadBlob } from '../api/http'

const props = defineProps({
  voiceId: { type: [Number, String], required: true },
  durationMs: { type: Number, default: 0 },
  compact: { type: Boolean, default: false },
})

const audio = ref(null)
const url = ref('')
const loading = ref(true)
const error = ref('')
const playing = ref(false)
const current = ref(0)
const total = ref(props.durationMs ? props.durationMs / 1000 : 0)
let objectUrl = ''

const progress = computed(() => (total.value > 0 ? Math.min(100, (current.value / total.value) * 100) : 0))
const currentText = computed(() => secondsText(current.value))
const totalText = computed(() => (total.value > 0 ? secondsText(total.value) : '--:--'))

function secondsText(value) {
  const sec = Math.max(0, Math.floor(value || 0))
  return `${String(Math.floor(sec / 60)).padStart(2, '0')}:${String(sec % 60).padStart(2, '0')}`
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const blob = await downloadBlob(`/voices/${props.voiceId}/content`)
    objectUrl = URL.createObjectURL(blob)
    url.value = objectUrl
  } catch (e) {
    error.value = e.message || '语音加载失败'
  } finally {
    loading.value = false
  }
}

async function toggle() {
  if (!audio.value || error.value) return
  if (audio.value.paused) {
    try {
      await audio.value.play()
    } catch {
      error.value = '当前浏览器无法播放这段音频'
    }
  } else {
    audio.value.pause()
  }
}

function onLoaded() {
  if (Number.isFinite(audio.value?.duration) && audio.value.duration > 0) total.value = audio.value.duration
}

function onTime() {
  current.value = audio.value?.currentTime || 0
}

function onEnded() {
  playing.value = false
  current.value = 0
  if (audio.value) audio.value.currentTime = 0
}

function seek(event) {
  if (!audio.value || total.value <= 0) return
  const value = Number(event.target.value)
  audio.value.currentTime = (value / 1000) * total.value
  current.value = audio.value.currentTime
}

function onError() {
  loading.value = false
  playing.value = false
  if (!error.value) error.value = '音频文件无法播放'
}

watch(() => props.voiceId, () => {
  if (objectUrl) URL.revokeObjectURL(objectUrl)
  url.value = ''
  load()
})

onMounted(load)
onBeforeUnmount(() => {
  if (audio.value) audio.value.pause()
  if (objectUrl) URL.revokeObjectURL(objectUrl)
})
</script>

<template>
  <div class="voice-player" :class="{ compact, 'has-error': error }">
    <button
      class="voice-play"
      type="button"
      :disabled="loading || Boolean(error)"
      :aria-label="playing ? '暂停播放' : '播放语音'"
      @click="toggle"
    >
      <span v-if="loading" class="voice-spinner" aria-hidden="true"></span>
      <Pause v-else-if="playing" :size="compact ? 15 : 17" fill="currentColor" />
      <Play v-else :size="compact ? 15 : 17" fill="currentColor" />
    </button>
    <div class="voice-body">
      <template v-if="error">
        <span class="voice-error">{{ error }}</span>
      </template>
      <template v-else>
        <div class="voice-track-wrap">
          <div class="voice-track">
            <span class="voice-track-fill" :style="{ width: `${progress}%` }"></span>
            <span class="voice-track-knob" :style="{ left: `${progress}%` }"></span>
          </div>
          <input
            class="voice-range"
            type="range"
            min="0"
            max="1000"
            step="1"
            :value="total > 0 ? Math.round((current / total) * 1000) : 0"
            :disabled="loading || total <= 0"
            aria-label="语音播放进度"
            @input="seek"
          />
        </div>
        <div class="voice-meta">
          <span class="voice-caption"><Volume2 :size="13" /> {{ loading ? '正在加载语音…' : playing ? '正在播放' : '语音原声' }}</span>
          <span class="voice-time">{{ currentText }} / {{ totalText }}</span>
        </div>
      </template>
    </div>
    <audio
      v-if="url"
      ref="audio"
      :src="url"
      preload="metadata"
      @loadedmetadata="onLoaded"
      @timeupdate="onTime"
      @play="playing = true"
      @pause="playing = false"
      @ended="onEnded"
      @error="onError"
    ></audio>
  </div>
</template>

<style scoped>
.voice-player {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 11px 13px;
  background: #f7f1e5;
  border: 1px solid #e8ddc8;
  border-radius: 11px;
  min-width: 0;
}

.voice-play {
  flex-shrink: 0;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: var(--green-deep);
  color: #f5d293;
  transition: background-color 0.16s;
}

.voice-play:hover:not(:disabled) {
  background: var(--green-dark);
}

.voice-play:disabled {
  opacity: 0.65;
}

.voice-body {
  flex: 1;
  min-width: 0;
}

.voice-track-wrap {
  position: relative;
  height: 18px;
  display: flex;
  align-items: center;
}

.voice-track {
  position: relative;
  width: 100%;
  height: 4px;
  border-radius: 4px;
  background: #dcd1bd;
}

.voice-track-fill {
  position: absolute;
  inset: 0 auto 0 0;
  border-radius: inherit;
  background: var(--amber);
  transition: width 0.08s linear;
}

.voice-track-knob {
  position: absolute;
  top: 50%;
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: var(--amber-deep);
  border: 2px solid #fff9ef;
  translate: -50% -50%;
  box-shadow: 0 1px 3px rgba(70, 40, 5, 0.22);
  pointer-events: none;
}

.voice-range {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  opacity: 0;
  cursor: pointer;
  margin: 0;
}

.voice-range:disabled {
  cursor: default;
}

.voice-meta {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  margin-top: -1px;
  color: var(--muted);
  font-size: 11.5px;
  line-height: 1.4;
}

.voice-caption {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.voice-time {
  font-variant-numeric: tabular-nums;
  letter-spacing: 0.01em;
  white-space: nowrap;
}

.voice-error {
  font-size: 12.5px;
  color: var(--red-deep);
}

.voice-spinner {
  width: 15px;
  height: 15px;
  border: 2px solid rgba(245, 210, 147, 0.35);
  border-top-color: #f5d293;
  border-radius: 50%;
  animation: spin 0.9s linear infinite;
}

.voice-player.has-error {
  background: var(--red-soft);
  border-color: #efc9bc;
}

.voice-player.compact {
  padding: 8px 10px;
  gap: 9px;
  background: #faf5eb;
}

.voice-player.compact .voice-play {
  width: 31px;
  height: 31px;
}
</style>
