<script setup>
import { onBeforeUnmount, ref, watch } from 'vue'
import {
  Compass, ShieldCheck, BriefcaseBusiness, MessagesSquare, BookMarked,
  Send, AudioLines, MapPin, CircleAlert, RefreshCw, Sparkles, ArrowRight,
  Megaphone, Route, ShieldAlert, History, CheckCircle2,
} from 'lucide-vue-next'
import { ticketApi } from '../api'

const props = defineProps({ ticket: { type: Object, required: true } })
const brief = ref(null)
const loading = ref(true)
const error = ref('')
let requestSeq = 0

async function load(silent = false) {
  const seq = ++requestSeq
  if (!silent) loading.value = true
  error.value = ''
  try {
    const data = await ticketApi.actionBrief(props.ticket.id)
    if (seq !== requestSeq) return
    brief.value = data
  } catch (e) {
    if (seq !== requestSeq) return
    error.value = e.message || '回声参谋暂时没有整理出行动卡，请重试'
  } finally {
    if (seq === requestSeq) loading.value = false
  }
}

watch(
  () => [props.ticket.id, props.ticket.status, props.ticket.updatedAt, (props.ticket.events || []).length, props.ticket.resonanceCount, props.ticket.echoCount],
  () => load(Boolean(brief.value)),
  { immediate: true },
)
onBeforeUnmount(() => { requestSeq += 1 })

function durationText(minutes) {
  if (minutes == null || minutes <= 0) return '未记录'
  if (minutes < 60) return `${minutes} 分钟`
  const h = Math.floor(minutes / 60)
  const m = minutes % 60
  return m ? `${h} 小时 ${m} 分` : `${h} 小时`
}
const kindIcon = { SAFETY: ShieldAlert, TOOLS: BriefcaseBusiness, HANDOFF: Route, REMARK: Megaphone }
const voiceLabel = { ORIGINAL: '原声起点', MERGED: '并入回声', RESONATED: '共鸣回声' }
</script>

<template>
  <div v-if="loading && !brief" class="panel brief-skeleton" aria-label="回声参谋正在整理行动卡">
    <div class="brief-skel-head"><div class="skeleton" style="width:44px;height:44px;border-radius:14px"></div><div><div class="skeleton" style="width:150px;height:13px"></div><div class="skeleton" style="width:280px;height:25px;margin-top:10px"></div></div></div>
    <div class="skeleton" style="width:80%;height:16px;margin-top:22px"></div><div class="skeleton" style="width:66%;height:13px;margin-top:10px"></div>
    <p><Sparkles :size="14" />回声参谋正在听齐这张工单里的每一种声音…</p>
  </div>
  <div v-else-if="error && !brief" class="panel brief-error" role="alert">
    <CircleAlert :size="20" /><div><strong>行动卡暂时没有整理出来</strong><p>{{ error }}</p></div>
    <button type="button" class="btn btn-secondary btn-sm" @click="load()"><RefreshCw :size="14" />重试</button>
  </div>
  <section v-else-if="brief" class="echo-action-brief" aria-label="回声参谋到场行动卡">
    <div class="brief-grain" aria-hidden="true"></div>
    <header class="brief-masthead">
      <div class="brief-emblem" aria-hidden="true"><i></i><i></i><Compass :size="25" :stroke-width="1.55" /></div>
      <div class="brief-heading">
        <p class="brief-kicker"><Sparkles :size="13" />回声参谋 · ECHO FIELD BRIEF<span>v1.5</span></p>
        <h2>到场行动卡 <small>把散落的声音，译成到场就能用的行动。</small></h2>
        <p class="brief-ticket"><span>{{ brief.ticketNo }}</span>{{ brief.title }}</p>
      </div>
      <div class="brief-executor">
        <small>本卡为谁整理</small>
        <strong>{{ brief.assigneeName || '待派单的技师' }}</strong>
        <span>{{ brief.assigneeName ? `${brief.assigneeTitle || '维修人员'} · ${brief.assigneeSkillTags || '技能待确认'}` : '派单后将显示技能匹配' }}</span>
      </div>
    </header>

    <div class="brief-headline">
      <div class="headline-mark" aria-hidden="true"><i></i><i></i><span>行动<br>原则</span></div>
      <div class="headline-copy">
        <small>{{ brief.headlineSource }}</small>
        <h3>{{ brief.headline }}</h3>
        <p><span>30 秒速读</span>{{ brief.readout }}</p>
      </div>
    </div>

    <div class="brief-ledger" aria-label="本卡引用的真实证据数量">
      <div><strong>{{ brief.fieldVoices.length }}</strong><span>条真实声音<small>原话 · 并单 · 共鸣</small></span></div>
      <i></i>
      <div><strong>{{ brief.historyCaseCount }}</strong><span>条历史处方<small>{{ brief.historyCaseCount ? `平均 ${durationText(brief.historicalAverageMinutes)}` : '暂无同类闭环样本' }}</small></span></div>
      <i></i>
      <div><strong>{{ brief.responseCues.length }}</strong><span>个要被回应的声音<small>完成后记得接住</small></span></div>
      <i></i>
      <div><strong>{{ brief.evidenceCount }}</strong><span>处可追溯证据<small>不凭空的行动建议</small></span></div>
    </div>

    <div class="brief-columns">
      <section class="brief-column before-column">
        <div class="brief-section-title"><span>01</span><div><h4><ShieldCheck :size="18" />出发前 60 秒</h4><p>先安全、再工具，把调度叮嘱带在身上。</p></div><em>BEFORE YOU GO</em></div>
        <ol class="brief-items">
          <li v-for="(item, index) in brief.beforeYouGo" :key="`${item.kind}-${index}`" :class="[item.kind.toLowerCase(), { urgent: item.urgent }]">
            <div class="brief-item-icon"><component :is="kindIcon[item.kind] || ShieldCheck" :size="18" :stroke-width="1.7" /></div>
            <div class="brief-item-copy">
              <div class="brief-item-head"><strong>{{ item.title }}</strong><span v-if="item.kind === 'SAFETY' && item.urgent">先保人</span></div>
              <p>{{ item.detail }}</p>
              <small><CheckCircle2 :size="11" />{{ item.evidence }}</small>
            </div>
          </li>
        </ol>
      </section>

      <section class="brief-column voices-column">
        <div class="brief-section-title"><span>02</span><div><h4><MessagesSquare :size="18" />别漏听这些声音</h4><p>真实原话原样引用——不止一个人在等这张单。</p></div><em>LISTEN FIRST</em></div>
        <div class="brief-voice-list">
          <article v-for="(voice, index) in brief.fieldVoices" :key="`${voice.sourceType}-${index}`" class="brief-voice" :class="voice.sourceType.toLowerCase()">
            <div class="brief-voice-head">
              <span class="voice-type">{{ voiceLabel[voice.sourceType] || voice.sourceLabel }}</span>
              <strong>{{ voice.author }}</strong>
              <span class="voice-ref">{{ voice.reference }}</span>
              <span v-if="voice.withVoice" class="voice-proof"><AudioLines :size="12" />{{ voice.voiceSeconds ? `${voice.voiceSeconds} 秒原声` : '附真实原声' }}</span>
            </div>
            <p>“{{ voice.text }}”</p>
          </article>
        </div>
        <div v-if="brief.responseCues.length" class="brief-promises">
          <div class="promise-title"><Send :size="15" /><span><strong>完成后，把话接住</strong><small>不只是修好，也要逐条回应等着的人。</small></span></div>
          <article v-for="(cue, index) in brief.responseCues" :key="`${cue.kind}-${index}`">
            <div class="promise-who"><ArrowRight :size="13" /><strong>{{ cue.audience }}</strong><span>{{ cue.kind === 'RESONATED' ? '共鸣回声' : '并入回声' }}</span></div>
            <p>“{{ cue.quote }}”</p>
            <div class="promise-ask"><Send :size="12" /><span>{{ cue.ask }}</span></div>
            <small>{{ cue.evidence }}</small>
          </article>
        </div>
      </section>
    </div>

    <section class="brief-history">
      <div class="brief-section-title light"><span>03</span><div><h4><BookMarked :size="18" />前人走过的路 · 历史处方</h4><p>只引用同类别真实已闭环工单的完成说明；不是模型编造的经验。</p></div><em>PROVEN MOVES</em></div>
      <div v-if="!brief.historyPrescriptions.length" class="history-empty">
        <History :size="23" :stroke-width="1.5" /><div><strong>还没有同类已闭环案例</strong><p>这张卡不会编造处方。请依据现场情况与安全规范处理，你的完成说明也会成为后来人的回声。</p></div>
      </div>
      <div v-else class="brief-history-grid" :class="{ single: brief.historyPrescriptions.length === 1 }">
        <article v-for="row in brief.historyPrescriptions" :key="row.ticketNo" class="history-prescription">
          <header>
            <div><span class="history-no">{{ row.ticketNo }}</span><span v-if="row.sameLocation" class="same-site">同地点</span></div>
            <div class="history-facts"><span><History :size="12" />闭环 {{ durationText(row.resolveMinutes) }}</span><span v-if="row.satisfaction"><b>{{ '★'.repeat(row.satisfaction) }}</b> {{ row.satisfaction }} 星</span></div>
          </header>
          <div class="history-location"><MapPin :size="12" />{{ row.locationName }}</div>
          <blockquote>{{ row.resolutionNote }}</blockquote>
          <div v-if="row.moves.length" class="history-moves">
            <small>从原文拆出的动作线索</small>
            <ol><li v-for="(move, i) in row.moves" :key="i"><span>{{ String(i + 1).padStart(2, '0') }}</span>{{ move }}</li></ol>
          </div>
          <footer>{{ row.evidence }}</footer>
        </article>
      </div>
      <p v-if="brief.historyPrescriptions.length" class="history-note"><CircleAlert :size="12" />历史平均用时只描述过去已闭环样本，不是对本次维修用时的预测或承诺；请结合现场判断。</p>
    </section>

    <footer class="brief-boundary"><CircleAlert :size="14" /><span>{{ brief.boundary }}</span></footer>
  </section>
</template>

<style scoped>
.echo-action-brief { position: relative; isolation: isolate; margin: 0 0 20px; padding: 25px 27px 18px; overflow: hidden; color: #eff6ec; background: radial-gradient(ellipse at 86% -8%, rgba(217,164,83,.25), transparent 36%), radial-gradient(ellipse at -5% 36%, rgba(57,135,108,.28), transparent 36%), linear-gradient(142deg, #0e2d28 0%, #133c32 52%, #102d29 100%); border: 1px solid #315d50; border-radius: 21px; box-shadow: 0 16px 38px rgba(17,54,45,.16), inset 0 1px rgba(255,255,255,.06); animation: briefEnter .42s ease-out both; }
@keyframes briefEnter { from { opacity: 0; transform: translateY(8px); } to { opacity: 1; transform: translateY(0); } }
.brief-grain { position: absolute; inset: 0; z-index: -1; opacity: .28; pointer-events: none; background-image: radial-gradient(rgba(239,217,174,.34) .7px, transparent .8px); background-size: 11px 11px; mask-image: linear-gradient(110deg, transparent 5%, #000 40%, transparent 90%); }
.brief-masthead { display: flex; align-items: center; gap: 13px; }
.brief-emblem { position: relative; flex-shrink: 0; width: 52px; height: 52px; display: grid; place-items: center; color: #f6d99d; border: 1px solid #b99259; border-radius: 16px 16px 16px 6px; background: linear-gradient(145deg, rgba(244,205,132,.2), rgba(244,205,132,.04)); }
.brief-emblem i { position: absolute; inset: -6px; border: 1px solid rgba(217,174,103,.3); border-radius: 21px 21px 21px 10px; }
.brief-emblem i:nth-child(2) { inset: -12px; opacity: .36; }
.brief-heading { flex: 1; min-width: 0; }
.brief-kicker { display: flex; align-items: center; gap: 5px; color: #eac581; font-family: var(--font-sans); font-size: 9.5px; font-weight: 700; letter-spacing: .16em; }
.brief-kicker span { margin-left: 4px; padding: 1px 5px; color: #14332d; background: #e8bf7c; border-radius: 4px; font-size: 8.5px; letter-spacing: .02em; }
.brief-heading h2 { display: flex; align-items: baseline; flex-wrap: wrap; gap: 5px 13px; margin-top: 3px; color: #fff9e9; font-family: var(--font-serif); font-size: 29px; font-weight: 700; letter-spacing: .02em; line-height: 1.32; }
.brief-heading h2 small { color: #b8d2c3; font-family: var(--font-sans); font-size: 10.5px; font-weight: 400; letter-spacing: .01em; }
.brief-ticket { margin-top: 4px; color: #c3d8cc; font-size: 11px; line-height: 1.55; }
.brief-ticket span { margin-right: 7px; color: #f0d5a4; font-family: var(--font-mono); font-size: 9.5px; letter-spacing: .04em; }
.brief-executor { flex-shrink: 0; align-self: stretch; max-width: 210px; display: flex; flex-direction: column; justify-content: center; padding: 8px 12px; text-align: right; border-left: 1px solid rgba(221,187,124,.25); }
.brief-executor small { color: #9bb8a9; font-size: 9px; }
.brief-executor strong { margin-top: 2px; color: #ffe9b9; font-family: var(--font-serif); font-size: 17px; font-weight: 700; }
.brief-executor span { margin-top: 2px; color: #a8c2b5; font-size: 9px; line-height: 1.5; }
.brief-headline { display: flex; align-items: center; gap: 15px; margin-top: 19px; padding: 16px 18px 15px; background: linear-gradient(100deg, rgba(235,193,122,.13), rgba(190,218,200,.045)); border: 1px solid rgba(220,181,110,.32); border-radius: 14px; }
.headline-mark { position: relative; flex-shrink: 0; width: 56px; height: 56px; display: grid; place-items: center; color: #49361e; background: radial-gradient(circle at 35% 30%, #ffe0a0, #daa558 70%, #c08a44); border-radius: 50%; box-shadow: 0 0 0 4px rgba(232,184,103,.1), 0 0 0 8px rgba(232,184,103,.055); }
.headline-mark i { position: absolute; inset: 7px; border: 1px solid rgba(91,63,29,.3); border-radius: 50%; }
.headline-mark i:nth-child(2) { inset: 12px; border-color: rgba(91,63,29,.2); }
.headline-mark span { position: relative; font-family: var(--font-serif); font-size: 11px; font-weight: 700; text-align: center; line-height: 1.25; letter-spacing: .04em; }
.headline-copy { flex: 1; min-width: 0; }
.headline-copy > small { color: #dcb77b; font-size: 9px; letter-spacing: .03em; }
.headline-copy h3 { margin-top: 2px; color: #fff2d4; font-family: var(--font-serif); font-size: 21px; font-weight: 700; line-height: 1.48; letter-spacing: .015em; }
.headline-copy p { display: flex; align-items: flex-start; gap: 7px; margin-top: 7px; color: #c7dacf; font-size: 10.5px; line-height: 1.8; }
.headline-copy p > span { flex-shrink: 0; padding: 0 5px; color: #f1d7a6; border: 1px solid rgba(236,196,128,.32); border-radius: 4px; font-size: 8.5px; line-height: 1.75; }
.brief-ledger { display: flex; align-items: stretch; justify-content: space-between; gap: 6px; margin-top: 17px; padding: 12px 8px 11px; border-top: 1px solid rgba(185,216,196,.14); border-bottom: 1px solid rgba(185,216,196,.14); }
.brief-ledger > div { flex: 1; display: flex; align-items: center; justify-content: center; gap: 7px; min-width: 0; }
.brief-ledger > i { flex-shrink: 0; width: 1px; background: rgba(185,216,196,.17); }
.brief-ledger strong { color: #ffdca1; font-family: var(--font-serif); font-size: 25px; font-weight: 700; line-height: 1; }
.brief-ledger span { color: #d7e6db; font-size: 10px; line-height: 1.4; }
.brief-ledger span small { display: block; color: #8caea0; font-size: 8px; font-weight: 400; margin-top: 1px; }
.brief-columns { display: grid; grid-template-columns: minmax(0, .94fr) minmax(0, 1.06fr); gap: 16px; margin-top: 20px; align-items: start; }
.brief-column { min-width: 0; padding: 16px 16px 15px; background: rgba(238,243,227,.975); color: #213f34; border: 1px solid rgba(209,224,209,.7); border-radius: 14px; box-shadow: 0 5px 13px rgba(6,29,23,.16); }
.brief-section-title { display: flex; align-items: center; gap: 8px; padding-bottom: 10px; border-bottom: 1px dashed #c6d6c8; }
.brief-section-title > span { flex-shrink: 0; align-self: flex-start; color: #b5762e; font-family: var(--font-mono); font-size: 10px; font-weight: 700; letter-spacing: .04em; padding-top: 3px; }
.brief-section-title > div { flex: 1; min-width: 0; }
.brief-section-title h4 { display: flex; align-items: center; gap: 5px; color: #214c3e; font-family: var(--font-serif); font-size: 16px; font-weight: 700; line-height: 1.35; }
.brief-section-title h4 svg { color: #42816e; }
.brief-section-title p { margin-top: 2px; color: #7a8c7f; font-size: 9px; line-height: 1.55; }
.brief-section-title em { align-self: flex-start; color: #aaaf9b; font-family: var(--font-mono); font-size: 7px; font-style: normal; letter-spacing: .12em; white-space: nowrap; padding-top: 3px; }
.brief-items { display: flex; flex-direction: column; gap: 8px; margin-top: 11px; list-style: none; }
.brief-items li { display: flex; align-items: flex-start; gap: 8px; padding: 9px 9px 8px; border: 1px solid #dbe6d9; border-radius: 9px; background: rgba(255,253,246,.78); }
.brief-items li.urgent { background: linear-gradient(100deg, #fff2e5, #fffaf0); border-color: #edcfb5; }
.brief-items li.tools { background: #f5f9f1; }
.brief-items li.remark { background: #fcf7e9; border-color: #eadfbe; }
.brief-items li.handoff { background: #f2f8f3; }
.brief-item-icon { flex-shrink: 0; width: 28px; height: 28px; display: grid; place-items: center; color: #3a7966; background: #e5f0e7; border-radius: 8px; }
.brief-items li.urgent .brief-item-icon { color: #b15d3d; background: #f9e0d1; }
.brief-items li.tools .brief-item-icon { color: #4b7f67; background: #e6f0e4; }
.brief-items li.remark .brief-item-icon { color: #9a7139; background: #f5e8c9; }
.brief-item-copy { flex: 1; min-width: 0; }
.brief-item-head { display: flex; flex-wrap: wrap; align-items: center; gap: 4px; }
.brief-item-head strong { color: #294f42; font-size: 11.5px; font-weight: 700; line-height: 1.5; }
.brief-item-head span { padding: 0 5px; color: #a34c34; background: #f7d8c9; border-radius: 3px; font-size: 8px; font-weight: 650; line-height: 1.6; }
.brief-item-copy > p { margin-top: 2px; color: #4f685b; font-size: 10.5px; line-height: 1.75; white-space: pre-wrap; overflow-wrap: anywhere; }
.brief-item-copy > small { display: flex; align-items: flex-start; gap: 3px; margin-top: 5px; color: #8b9783; font-size: 8.5px; line-height: 1.55; }
.brief-item-copy > small svg { flex-shrink: 0; margin-top: 1px; color: #6b9e83; }
.voices-column { background: #fbf7ed; border-color: #e9dcc3; }
.voices-column .brief-section-title { border-color: #dfd1b7; }
.voices-column .brief-section-title h4 { color: #5a4227; }
.voices-column .brief-section-title h4 svg { color: #bd823f; }
.brief-voice-list { display: flex; flex-direction: column; gap: 8px; margin-top: 11px; }
.brief-voice { padding: 9px 10px 8px; border-radius: 9px; border: 1px solid #d8e6da; background: rgba(255,253,247,.8); }
.brief-voice.merged { border-color: #e4d6b8; background: #fbf1da; }
.brief-voice.resonated { border-color: #e8c7ca; background: #fcf0ee; }
.brief-voice-head { display: flex; flex-wrap: wrap; align-items: center; gap: 4px 6px; color: #79897b; font-size: 8.5px; }
.brief-voice-head .voice-type { padding: 1px 5px; color: #2e705b; background: #e0efe2; border-radius: 3px; font-size: 8px; font-weight: 700; }
.brief-voice.merged .voice-type { color: #825a20; background: #f4e3bc; }
.brief-voice.resonated .voice-type { color: #9a4b53; background: #f6e0df; }
.brief-voice-head strong { color: #4e5b4d; font-size: 10px; font-weight: 650; }
.voice-ref { margin-left: auto; color: #9c9f8d; font-family: var(--font-mono); font-size: 8px; }
.voice-proof { display: inline-flex; align-items: center; gap: 2px; color: #a05a64; font-size: 8px; }
.brief-voice > p { margin-top: 5px; color: #344c40; font-family: var(--font-serif); font-size: 12.5px; line-height: 1.76; overflow-wrap: anywhere; }
.brief-voice.resonated > p { color: #664047; }
.brief-promises { margin-top: 14px; padding-top: 11px; border-top: 1px dashed #dfd0b7; }
.promise-title { display: flex; align-items: flex-start; gap: 6px; color: #986535; margin-bottom: 8px; }
.promise-title svg { margin-top: 2px; flex-shrink: 0; }
.promise-title span { display: block; }
.promise-title strong { display: block; color: #72512f; font-family: var(--font-serif); font-size: 13px; font-weight: 700; line-height: 1.4; }
.promise-title small { display: block; margin-top: 1px; color: #9a8d72; font-size: 8.5px; }
.brief-promises article { position: relative; padding: 8px 9px 8px 11px; margin-top: 6px; background: rgba(244,231,213,.65); border-left: 2px solid #d49e62; border-radius: 0 8px 8px 0; }
.promise-who { display: flex; flex-wrap: wrap; align-items: center; gap: 4px; color: #865b2f; }
.promise-who strong { font-size: 10.5px; }
.promise-who span { padding: 0 4px; color: #976d46; background: #f0ddc2; border-radius: 3px; font-size: 8px; }
.brief-promises article > p { margin-top: 3px; color: #6e5b47; font-family: var(--font-serif); font-size: 11px; line-height: 1.64; }
.promise-ask { display: flex; align-items: flex-start; gap: 4px; margin-top: 4px; color: #635949; font-size: 9.5px; line-height: 1.62; }
.promise-ask svg { flex-shrink: 0; margin-top: 2px; color: #a87842; }
.brief-promises article > small { display: block; margin-top: 4px; color: #a29a83; font-size: 8px; line-height: 1.5; }
.brief-history { margin-top: 17px; padding: 15px 16px 14px; background: rgba(235,243,227,.975); color: #25493b; border: 1px solid rgba(207,223,203,.68); border-radius: 14px; box-shadow: 0 5px 13px rgba(6,29,23,.16); }
.brief-section-title.light { border-color: #c7d8c8; }
.brief-section-title.light h4 { color: #2c5242; }
.brief-section-title.light p { color: #768b7e; }
.brief-history-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 11px; margin-top: 11px; }
.brief-history-grid.single { grid-template-columns: 1fr; }
.history-prescription { min-width: 0; padding: 11px 12px 9px; background: #fffdf6; border: 1px solid #d7e3d2; border-radius: 10px; }
.history-prescription header { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 4px 9px; }
.history-prescription header > div { display: flex; align-items: center; gap: 5px; }
.history-no { color: #2e735d; font-family: var(--font-mono); font-size: 9.5px; font-weight: 700; letter-spacing: .02em; }
.same-site { padding: 0 5px; color: #99601e; background: #f7e7c6; border-radius: 3px; font-size: 8px; }
.history-facts { color: #7c8b78; font-size: 8.5px; }
.history-facts span { display: inline-flex; align-items: center; gap: 3px; }
.history-facts b { color: #d39a41; font-size: 10px; letter-spacing: 1px; }
.history-location { display: flex; align-items: center; gap: 3px; margin-top: 4px; color: #849484; font-size: 9px; }
.history-prescription blockquote { margin: 8px 0 0; padding: 1px 0 1px 9px; border-left: 2px solid #d6a360; color: #314e40; font-family: var(--font-serif); font-size: 13px; line-height: 1.75; overflow-wrap: anywhere; }
.history-moves { margin-top: 8px; }
.history-moves > small { color: #8d9c89; font-size: 8px; letter-spacing: .03em; }
.history-moves ol { display: flex; flex-wrap: wrap; gap: 5px; margin-top: 4px; list-style: none; }
.history-moves li { display: inline-flex; align-items: center; gap: 5px; padding: 3px 7px 3px 4px; color: #406759; background: #eef5e9; border: 1px solid #d9e6d6; border-radius: 6px; font-size: 10px; line-height: 1.55; }
.history-moves li span { display: inline-grid; place-items: center; width: 17px; height: 17px; color: #d79c4e; background: #234f40; border-radius: 50%; font-family: var(--font-mono); font-size: 7px; }
.history-prescription footer { margin-top: 8px; color: #97a18e; font-size: 8px; line-height: 1.5; }
.history-empty { display: flex; align-items: center; gap: 10px; margin-top: 11px; padding: 15px 13px; color: #748778; background: #f8f9ed; border: 1px dashed #bfcfb8; border-radius: 9px; }
.history-empty svg { flex-shrink: 0; }
.history-empty strong { display: block; color: #426250; font-family: var(--font-serif); font-size: 13px; }
.history-empty p { margin-top: 2px; font-size: 10px; line-height: 1.7; }
.history-note { display: flex; align-items: flex-start; gap: 4px; margin-top: 9px; color: #8a998a; font-size: 8.5px; line-height: 1.65; }
.history-note svg { flex-shrink: 0; margin-top: 1px; }
.brief-boundary { display: flex; align-items: flex-start; gap: 6px; margin-top: 13px; padding: 0 2px; color: #9fbcb0; font-size: 9px; line-height: 1.72; }
.brief-boundary svg { flex-shrink: 0; margin-top: 1px; color: #d9b779; }
.brief-skeleton { padding: 22px; border-radius: 18px; background: linear-gradient(140deg, #14362f, #102d28); min-height: 154px; }
.brief-skel-head { display: flex; gap: 11px; align-items: center; }
.brief-skeleton .skeleton { background: linear-gradient(90deg, rgba(255,255,255,.08), rgba(255,255,255,.16), rgba(255,255,255,.08)); }
.brief-skeleton p { display: flex; align-items: center; gap: 5px; margin-top: 17px; color: #a9c8b9; font-size: 11px; }
.brief-error { display: flex; align-items: center; gap: 10px; margin-bottom: 18px; padding: 15px 17px; border: 1px solid #eacbb8; border-radius: 13px; background: #fff6ed; color: #925b44; }
.brief-error > div { flex: 1; }
.brief-error strong { display: block; font-size: 13px; }
.brief-error p { margin-top: 2px; font-size: 11px; }
@media (max-width: 980px) {
  .brief-columns { grid-template-columns: 1fr; }
  .brief-executor { display: none; }
  .brief-heading h2 { font-size: 25px; }
  .brief-headline { align-items: flex-start; }
  .headline-copy h3 { font-size: 19px; }
}
@media (max-width: 680px) {
  .echo-action-brief { padding: 19px 14px 15px; border-radius: 17px; }
  .brief-heading h2 small { flex-basis: 100%; }
  .brief-ledger { display: grid; grid-template-columns: 1fr 1fr; gap: 11px 4px; }
  .brief-ledger > i { display: none; }
  .brief-ledger > div { justify-content: flex-start; padding-left: 6px; }
  .brief-headline { gap: 10px; padding: 12px; }
  .headline-mark { width: 44px; height: 44px; }
  .headline-copy h3 { font-size: 17px; }
  .headline-copy p { flex-direction: column; gap: 4px; }
  .brief-section-title em { display: none; }
  .brief-history-grid { grid-template-columns: 1fr; }
  .voice-ref { margin-left: 0; flex-basis: 100%; }
  .brief-history { padding: 13px 11px; }
}
@media (prefers-reduced-motion: reduce) { .echo-action-brief { animation: none; } }
</style>
