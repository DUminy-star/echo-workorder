<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { HeartPulse, CheckCircle2, RotateCcw, LoaderCircle, CircleAlert, ArrowRight, Clock3, ShieldCheck, Sparkles } from 'lucide-vue-next'
import { recheckApi } from '../api'
import { useAuthStore } from '../stores/auth'
import { formatDateTime } from '../utils/format'

const props = defineProps({ ticket: { type: Object, required: true } })
const emit = defineEmits(['updated'])
const auth = useAuthStore()
const plan = ref(null)
const loading = ref(true)
const saving = ref('')
const error = ref('')
const note = ref('')
let seq = 0

const isOwner = computed(() => auth.role === 'REPORTER' && auth.user?.id === props.ticket.reporterId)
const pending = computed(() => plan.value?.status === 'PENDING')
const dueLabel = computed(() => plan.value?.overdue ? '复诊时间已到，请告诉我们现在还好吗' : '计划复诊时间 ' + (plan.value ? formatDateTime(plan.value.dueAt) : ''))

async function load() {
  if (!isOwner.value) { loading.value = false; return }
  const current = ++seq
  loading.value = true; error.value = ''
  try {
    const rows = await recheckApi.mine()
    if (current !== seq) return
    plan.value = (rows || []).find(r => r.ticketId === props.ticket.id) || null
  } catch (e) { if (current === seq) error.value = e.message || '回声复诊暂时无法加载' }
  finally { if (current === seq) loading.value = false }
}

async function answer(outcome) {
  if (saving.value || !pending.value) return
  const text = note.value.trim()
  if (outcome === 'RECURRED' && !text) { error.value = '问题又出现了：请用一句话说说这次看到的现象，方便调度员和师傅带上合适的工具。'; return }
  saving.value = outcome; error.value = ''
  try {
    plan.value = await recheckApi.respond(props.ticket.id, { outcome, note: text || null })
    emit('updated')
  } catch (e) { error.value = e.message || '复诊结果暂时没有记录成功，请稍后再试' }
  finally { saving.value = '' }
}
onMounted(load)
watch(() => [props.ticket.id, props.ticket.status], () => load())
</script>

<template>
  <section v-if="isOwner && !loading && plan" class="echo-recheck" :class="plan.status.toLowerCase()" aria-label="回声复诊">
    <div class="recheck-top">
      <div class="recheck-emblem"><HeartPulse :size="23" :stroke-width="1.65" /><i></i></div>
      <div class="recheck-heading">
        <p class="recheck-kicker">ECHO RECHECK · v1.6 回声不息</p>
        <h2>回声复诊 <small>修好了不是句号，后来还好吗？</small></h2>
      </div>
      <span class="recheck-state" :class="plan.status.toLowerCase()">
        <template v-if="plan.status === 'PENDING'">待复诊</template>
        <template v-else-if="plan.status === 'RECOVERED'"><CheckCircle2 :size="13" />已康复</template>
        <template v-else><RotateCcw :size="13" />复发返修</template>
      </span>
    </div>
    <template v-if="pending">
      <p class="recheck-question"><ShieldCheck :size="16" /><span>{{ dueLabel }}。这不是满意度打分，而是给修复结果一次真实的时间检验；只有原报修人本人可以回答一次。</span></p>
      <label class="recheck-note-label" for="recheck-note">给未来留一句现场观察 <small>已康复可不填；若复发，请写清这次看到的现象</small></label>
      <textarea id="recheck-note" v-model="note" maxlength="500" rows="2" placeholder="例如：用了两天一直很稳，没有再漏；或：今天早上同一位置又开始滴水，比上次慢了。" :disabled="Boolean(saving)"></textarea>
      <div class="recheck-actions">
        <button type="button" class="recheck-btn recover" :disabled="Boolean(saving)" @click="answer('RECOVERED')"><LoaderCircle v-if="saving === 'RECOVERED'" :size="15" class="spin" /><CheckCircle2 v-else :size="16" />已经好了，确认康复</button>
        <button type="button" class="recheck-btn recur" :disabled="Boolean(saving)" @click="answer('RECURRED')"><LoaderCircle v-if="saving === 'RECURRED'" :size="15" class="spin" /><RotateCcw v-else :size="15" />还没好，又出现了</button>
        <span class="recheck-hint"><Clock3 :size="12" />复发会自动生成关联返修票并保底升为高优先级，不会抹掉这次真实闭环。</span>
      </div>
    </template>
    <div v-else-if="plan.status === 'RECOVERED'" class="recheck-result recovered-result">
      <ShieldCheck :size="20" /><div><strong>已确认康复，感谢你为这次修复画上真实的句号。</strong><p>{{ plan.respondedAt ? formatDateTime(plan.respondedAt) : '刚刚' }} 回应<template v-if="plan.note">：“{{ plan.note }}”</template></p></div>
    </div>
    <div v-else class="recheck-result recurred-result">
      <RotateCcw :size="20" /><div><strong>已记录复发，系统已为你自动建立关联返修票 {{ plan.followupTicketNo || '' }}，无需重复描述地点和类型。</strong><p>{{ plan.respondedAt ? formatDateTime(plan.respondedAt) : '刚刚' }} 回应：“{{ plan.note }}” · 原工单仍保留真实验收与足迹。</p><router-link v-if="plan.followupTicketId" :to="`/tickets/${plan.followupTicketId}`">查看关联返修票 <ArrowRight :size="13" /></router-link></div>
    </div>
    <div v-if="error" class="recheck-error" role="alert"><CircleAlert :size="14" />{{ error }}</div>
    <p class="recheck-foot"><Sparkles :size="11" />闭环之后仍被记得：你的复诊结果会帮助下一位遇到同样问题的同学，也让调度员看见真正的复发，而不只是漂亮的一次验收分。</p>
  </section>
</template>

<style scoped>
.echo-recheck { position: relative; margin: 0 0 16px; padding: 19px 21px 14px; color: #264a3e; background: radial-gradient(ellipse at 96% -10%, rgba(227,179,102,.28), transparent 45%), linear-gradient(135deg, #f3f9f1, #fbf7ea); border: 1px solid #bcd7c5; border-radius: 16px; box-shadow: 0 7px 18px rgba(27,76,58,.07); overflow: hidden; }
.echo-recheck::before { content: ''; position: absolute; left: 0; top: 0; bottom: 0; width: 3px; background: linear-gradient(#2e8069,#dea35b); }
.recheck-top { display: flex; align-items: center; gap: 10px; }
.recheck-emblem { position: relative; flex-shrink: 0; width: 43px; height: 43px; display: grid; place-items: center; color: #fff2d2; background: linear-gradient(145deg,#2c8068,#14473a); border-radius: 50% 50% 50% 12px; box-shadow: 0 5px 12px rgba(22,80,62,.19); }
.recheck-emblem i { position: absolute; inset: -5px; border: 1px solid rgba(204,160,89,.5); border-radius: 50%; }
.recheck-heading { flex: 1; min-width: 0; }
.recheck-kicker { color: #a5702a; font-size: 8.5px; font-weight: 700; letter-spacing: .13em; }
.recheck-heading h2 { display: flex; align-items: baseline; flex-wrap: wrap; gap: 4px 10px; color: #1f4f40; font-family: var(--font-serif); font-size: 21px; line-height: 1.35; }
.recheck-heading h2 small { color: #788b7d; font-family: var(--font-sans); font-size: 10.5px; font-weight: 400; }
.recheck-state { display: inline-flex; align-items: center; gap: 3px; flex-shrink: 0; padding: 4px 8px; border-radius: 6px; font-size: 10px; font-weight: 650; }
.recheck-state.pending { color: #8b662d; background: #f7ead0; }
.recheck-state.recovered { color: #206550; background: #dff1e5; }
.recheck-state.recurred { color: #9a4a3b; background: #f8e0d8; }
.recheck-question { display: flex; align-items: flex-start; gap: 6px; margin-top: 12px; padding: 9px 11px; color: #416756; background: rgba(255,253,244,.82); border: 1px solid #d7e5d6; border-radius: 9px; font-family: var(--font-serif); font-size: 13px; line-height: 1.75; }
.recheck-question svg { flex-shrink: 0; margin-top: 3px; color: #388772; }
.recheck-note-label { display: flex; justify-content: space-between; align-items: baseline; gap: 5px 12px; flex-wrap: wrap; margin-top: 11px; color: #4f695c; font-size: 10px; font-weight: 650; }
.recheck-note-label small { color: #989783; font-size: 9px; font-weight: 400; }
.echo-recheck textarea { width: 100%; margin-top: 5px; padding: 8px 10px; color: #344e42; background: #fffef8; border: 1px solid #d4dfcd; border-radius: 8px; font: inherit; font-size: 11.5px; line-height: 1.7; resize: vertical; outline: none; }
.echo-recheck textarea:focus { border-color: #75aa96; box-shadow: 0 0 0 3px rgba(61,131,108,.1); }
.recheck-actions { display: flex; align-items: center; flex-wrap: wrap; gap: 7px; margin-top: 9px; }
.recheck-btn { display: inline-flex; align-items: center; gap: 5px; padding: 6px 12px; border-radius: 8px; border: 1px solid transparent; font: inherit; font-size: 11px; font-weight: 650; cursor: pointer; transition: transform .16s, box-shadow .16s; }
.recheck-btn:hover:not(:disabled) { transform: translateY(-1px); box-shadow: 0 4px 9px rgba(31,82,64,.12); }
.recheck-btn:disabled { opacity: .56; cursor: wait; }
.recheck-btn.recover { color: #f7fff8; background: linear-gradient(120deg,#2a7962,#1b604e); }
.recheck-btn.recur { color: #94462e; background: #fff3e9; border-color: #e8c1a9; }
.recheck-hint { display: inline-flex; align-items: flex-start; gap: 3px; flex: 1; min-width: 190px; color: #8a907b; font-size: 9px; line-height: 1.6; }
.recheck-hint svg { flex-shrink: 0; margin-top: 1px; }
.recheck-result { display: flex; align-items: flex-start; gap: 8px; margin-top: 12px; padding: 11px 12px; border: 1px solid #c5ddcd; background: #edf8ef; border-radius: 10px; color: #2e705b; }
.recheck-result.recurred-result { color: #9c583a; background: #fff4e9; border-color: #eed3b6; }
.recheck-result > svg { flex-shrink: 0; margin-top: 2px; }
.recheck-result strong { display: block; color: #285b49; font-family: var(--font-serif); font-size: 13.5px; line-height: 1.6; }
.recurred-result strong { color: #804a31; }
.recheck-result p { margin-top: 2px; color: #6b8478; font-size: 10px; line-height: 1.7; }
.recurred-result p { color: #98725a; }
.recheck-result a { display: inline-flex; align-items: center; gap: 3px; margin-top: 6px; color: #9a5633; font-size: 10.5px; font-weight: 650; text-decoration: none; }
.recheck-error { display: flex; align-items: center; gap: 5px; margin-top: 8px; padding: 6px 8px; color: #9a4e3c; background: #fce8df; border: 1px solid #f0cfbf; border-radius: 7px; font-size: 10.5px; line-height: 1.6; }
.recheck-foot { display: flex; align-items: flex-start; gap: 4px; margin-top: 10px; padding-top: 7px; border-top: 1px dashed #d4e1d2; color: #959a87; font-size: 9px; line-height: 1.6; }
.recheck-foot svg { flex-shrink: 0; margin-top: 1px; color: #bb8b4c; }
@media (max-width: 700px) { .echo-recheck { padding: 15px 13px 12px; } .recheck-state { display: none; } .recheck-hint { min-width: 100%; } .recheck-heading h2 { font-size: 19px; } }
</style>
