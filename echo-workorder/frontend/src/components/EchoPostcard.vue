<script setup>
import { computed } from 'vue'
import { BadgeCheck, Download, Feather } from 'lucide-vue-next'
import { useToastStore } from '../stores/toast'
import { buildEchoPostcardSvg } from '../utils/echoPostcard'

const props = defineProps({ ticket: { type: Object, required: true } })
const toast = useToastStore()
const svg = computed(() => buildEchoPostcardSvg(props.ticket))

function download() {
  if (!props.ticket?.ticketNo) return
  const blob = new Blob([svg.value], { type: 'image/svg+xml;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = `修复回声签_${props.ticket.ticketNo}.svg`
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
  window.setTimeout(() => URL.revokeObjectURL(url), 1500)
  toast.success('修复回声签已保存为 SVG，可打印或留作纪念')
}
</script>

<template>
  <section class="panel detail-card echo-postcard-panel" aria-labelledby="postcard-title">
    <header class="postcard-head">
      <div>
        <div class="postcard-kicker"><Feather :size="17" :stroke-width="1.8" />修复回声签<span class="postcard-new">v1.3</span></div>
        <p class="postcard-sub"><BadgeCheck :size="13" />这张签由工单里的真实描述、原声、参与回声、维修用时与验收反馈生成，不是模板海报。</p>
      </div>
      <button type="button" class="btn btn-secondary postcard-save" @click="download"><Download :size="15" />保存回声签 SVG</button>
    </header>
    <div class="postcard-frame" v-html="svg"></div>
    <p class="postcard-foot">可保存为独立 SVG 文件，在浏览器或矢量软件中查看、打印。<span>每一张都只属于这一声真实的报修。</span></p>
  </section>
</template>

<style scoped>
.echo-postcard-panel { padding: 19px 20px 13px; background: #fbf7ed; border-color: #e3d3b7; box-shadow: none; }
.postcard-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 13px; margin-bottom: 12px; }
.postcard-kicker { display: flex; align-items: center; gap: 6px; color: #80532a; font-family: var(--font-serif); font-size: 18px; font-weight: 700; line-height: 1.4; }
.postcard-kicker svg { color: #b97b42; }
.postcard-new { padding: 1px 5px; border-radius: 4px; color: #95602f; background: #f5e5cb; font-family: var(--font-sans); font-size: 9px; font-weight: 650; letter-spacing: .04em; }
.postcard-sub { display: flex; align-items: flex-start; gap: 4px; margin-top: 3px; color: #8d806e; font-size: 10.5px; line-height: 1.65; }
.postcard-sub svg { flex-shrink: 0; margin-top: 2px; color: #a48a68; }
.postcard-save { flex-shrink: 0; height: 34px; min-height: 34px; padding: 0 11px; font-size: 11px; white-space: nowrap; }
.postcard-frame { overflow: hidden; border-radius: 18px; box-shadow: 0 12px 29px rgba(11, 43, 34, .18); line-height: 0; }
.postcard-frame :deep(svg) { display: block; width: 100%; height: auto; }
.postcard-foot { display: flex; justify-content: space-between; flex-wrap: wrap; gap: 3px 12px; margin-top: 9px; color: #968b79; font-size: 9.5px; line-height: 1.6; }
.postcard-foot span { color: #a28e72; }
@media (max-width: 760px) { .postcard-head { flex-direction: column; } .postcard-frame { border-radius: 11px; } .postcard-foot { flex-direction: column; } }
</style>
