import { onBeforeUnmount, ref } from 'vue'

export function useVoiceRecorder(onComplete) {
  const recording = ref(false)
  const seconds = ref(0)
  const error = ref('')
  const supported = typeof navigator !== 'undefined'
    && Boolean(navigator.mediaDevices?.getUserMedia)
    && typeof window !== 'undefined'
    && Boolean(window.MediaRecorder)

  let mediaRecorder = null
  let stream = null
  let chunks = []
  let timer = null
  let cancelled = false
  let startedAt = 0

  function stopTimer() {
    if (timer) {
      window.clearInterval(timer)
      timer = null
    }
  }

  function releaseStream() {
    if (stream) {
      stream.getTracks().forEach((track) => track.stop())
      stream = null
    }
  }

  function stopTracksLater() {
    window.setTimeout(releaseStream, 150)
  }

  async function start() {
    error.value = ''
    if (!supported) {
      error.value = '当前浏览器不支持网页录音，请改用“上传音频”或直接文字报修。'
      return false
    }
    if (recording.value) return true
    try {
      stream = await navigator.mediaDevices.getUserMedia({
        audio: { echoCancellation: true, noiseSuppression: true, autoGainControl: true },
      })
    } catch (e) {
      if (e.name === 'NotAllowedError' || e.name === 'SecurityError') {
        error.value = '没有获得麦克风权限，请在浏览器地址栏允许麦克风，或改用上传音频。'
      } else if (e.name === 'NotFoundError') {
        error.value = '没有检测到可用的麦克风，请改用上传音频。'
      } else {
        error.value = '无法启动麦克风，请检查设备后重试，或改用上传音频。'
      }
      return false
    }
    const candidates = ['audio/webm;codecs=opus', 'audio/webm', 'audio/mp4', 'audio/ogg;codecs=opus']
    const mimeType = candidates.find((type) => {
      try { return window.MediaRecorder.isTypeSupported(type) } catch { return false }
    }) || ''
    chunks = []
    cancelled = false
    try {
      mediaRecorder = mimeType ? new window.MediaRecorder(stream, { mimeType }) : new window.MediaRecorder(stream)
    } catch {
      releaseStream()
      error.value = '当前浏览器无法创建录音，请改用上传音频。'
      return false
    }
    mediaRecorder.ondataavailable = (event) => {
      if (event.data && event.data.size > 0) chunks.push(event.data)
    }
    mediaRecorder.onerror = () => {
      error.value = '录音过程中出现异常，请重新录制或上传音频。'
      recording.value = false
      stopTimer()
      releaseStream()
    }
    mediaRecorder.onstop = () => {
      stopTimer()
      recording.value = false
      const shouldSend = !cancelled && chunks.length > 0
      const type = (mediaRecorder && mediaRecorder.mimeType) || mimeType || 'audio/webm'
      const blob = new Blob(chunks, { type })
      stopTracksLater()
      if (shouldSend) {
        const ext = type.includes('mp4') ? 'm4a' : type.includes('ogg') ? 'ogg' : 'webm'
        const stamp = new Date()
        const name = `现场录音-${stamp.getHours()}${String(stamp.getMinutes()).padStart(2, '0')}${String(stamp.getSeconds()).padStart(2, '0')}.${ext}`
        const file = new File([blob], name, { type })
        onComplete?.(file, blob)
      }
    }
    startedAt = Date.now()
    seconds.value = 0
    recording.value = true
    mediaRecorder.start(250)
    timer = window.setInterval(() => {
      seconds.value = Math.min(179, Math.floor((Date.now() - startedAt) / 1000))
      if (seconds.value >= 180) stop()
    }, 250)
    return true
  }

  function stop() {
    if (mediaRecorder && mediaRecorder.state !== 'inactive') {
      try { mediaRecorder.stop() } catch { recording.value = false }
    } else {
      recording.value = false
    }
    stopTimer()
  }

  function cancel() {
    cancelled = true
    stop()
    releaseStream()
  }

  onBeforeUnmount(() => {
    cancelled = true
    stopTimer()
    try {
      if (mediaRecorder && mediaRecorder.state !== 'inactive') mediaRecorder.stop()
    } catch {
      // ignore
    }
    releaseStream()
  })

  return { recording, seconds, error, supported, start, stop, cancel }
}
