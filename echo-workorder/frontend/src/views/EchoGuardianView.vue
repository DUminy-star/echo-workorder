<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { ShieldCheck, TimerReset, HeartPulse, RefreshCw, ArrowRight, CircleAlert, CircleCheck, Clock3, RotateCcw, RadioTower, Activity, HeartHandshake, Flame, Sparkles } from 'lucide-vue-next'
import { recheckApi } from '../api'
import { useToastStore } from '../stores/toast'
import { formatDateTime, formatMinutes, initials } from '../utils/format'
import { formatSlaSpan } from '../utils/sla'

const toast = useToastStore()
const data = ref(null)
const loading = ref(true)
const refreshing = ref(false)
const error = ref('')
const now = ref(Date.now())
let timer = null

async function load(silent = false) {
  if (!silent) loading.value = true
  if (silent) refreshing.value = true
  error.value = ''
  try { data.value = await recheckApi.guardian(); now.value = Date.now() } catch (e) { error.value = e.message || '值守台加载失败' }
  finally { loading.value = false; refreshing.value = false }
}
async function refresh() { await load(true); if (!error.value) toast.success('值守数据已刷新') }
onMounted(() => { load(); timer = window.setInterval(() => { now.value = Date.now() }, 30000) })
onBeforeUnmount(() => { if (timer) window.clearInterval(timer) })

const stateText = { OVERDUE: '已超时', DUE_SOON: '即将到时', ON_TRACK: '守约推进中', PAUSED: '待验收 · 计时暂停' }
const outcomeText = { PENDING: '待复诊', RECOVERED: '已康复', RECURRED: '复发返修' }
const activeSla = computed(() => (data.value?.slaTickets || []).filter(t => t.state !== 'PAUSED'))
function remainingLabel(t) {
  const diff = Math.ceil((new Date(t.dueAt).getTime() - now.value) / 60000)
  return diff < 0 ? `已超时 ${formatSlaSpan(-diff)}` : `剩余 ${formatSlaSpan(diff)}`
}
function dueSoonNote(t) { return t.state === 'ON_TRACK' ? '目标内' : t.state === 'PAUSED' ? '不计时' : remainingLabel(t) }
</script>

<template>
  <div class="page-wrap guardian-page">
    <header class="page-head">
      <div>
        <p class="guardian-eyebrow"><ShieldCheck :size="15" /> ECHO GUARDIAN · 服务承诺 × 修复后守护</p>
        <h1 class="page-title">回声值守台</h1>
        <p class="page-sub">别人有的 <strong>SLA 时限治理</strong> 我们有；别人没有的 <strong>修后复诊与复发返修链路</strong> 我们也有。让承诺看得见，让复发有人管。</p>
      </div>
      <div class="page-actions">
        <router-link to="/dispatch" class="btn btn-secondary"><RadioTower :size="16" />回到工单调度</router-link>
        <button class="btn btn-accent" type="button" :disabled="refreshing" @click="refresh"><RefreshCw :size="16" :class="{ spin: refreshing }" />{{ refreshing ? '刷新中' : '刷新守护数据' }}</button>
      </div>
    </header>

    <div v-if="loading && !data" class="guardian-loading"><div class="guardian-skel"></div><div class="guardian-skel small"></div><p><Sparkles :size="15" />值守台正在听齐每一个承诺与每一张闭环后的回声…</p></div>
    <div v-else-if="error && !data" class="panel guardian-error"><CircleAlert :size="23" /><div><strong>暂时读不到值守数据</strong><p>{{ error }}</p></div><button class="btn btn-secondary" @click="load()"><RefreshCw :size="15" />重试</button></div>

    <template v-else-if="data">
      <section class="guardian-hero">
        <div class="hero-shield"><i></i><i></i><ShieldCheck :size="35" :stroke-width="1.35" /><span>声<br>声<br>有<br>应</span></div>
        <div class="hero-copy">
          <p class="hero-kicker"><Sparkles :size="13" />从“受理—修复—验收”到“承诺—守护—复诊—复发返修”</p>
          <h2>把服务时限放在明面上，<br><em>把修复后的日子也放在心上。</em></h2>
          <p>现在有 <strong>{{ data.trackedCount }}</strong> 张在办单正在接受 SLA 计时，<strong>{{ data.slaOverdue }}</strong> 张已超时需要接手；<strong>{{ data.recheckPending }}</strong> 张闭环单等待报修人的回声复诊，其中 <strong>{{ data.recheckPendingOverdue }}</strong> 张已到复诊时间。</p>
        </div>
        <div class="hero-stamp"><small>真实数据更新</small><strong>{{ formatDateTime(data.generatedAt) }}</strong><span>每 30 秒自动走时</span></div>
      </section>

      <div class="guardian-metrics six">
        <div class="gmetric overdue"><div class="gm-icon"><Flame :size="18" /></div><div><span>SLA 已超时</span><strong>{{ data.slaOverdue }}</strong><small>立即介入 · 红色警报</small></div></div>
        <div class="gmetric soon"><div class="gm-icon"><TimerReset :size="18" /></div><div><span>即将到时</span><strong>{{ data.slaDueSoon }}</strong><small>提前接管 · 还来得及</small></div></div>
        <div class="gmetric ontrack"><div class="gm-icon"><Activity :size="18" /></div><div><span>守约推进中</span><strong>{{ data.slaOnTrack }}</strong><small>计时中 {{ data.trackedCount }} 单</small></div></div>
        <div class="gmetric pending"><div class="gm-icon"><HeartPulse :size="18" /></div><div><span>待复诊</span><strong>{{ data.recheckPending }}</strong><small>{{ data.recheckPendingOverdue }} 单已到期</small></div></div>
        <div class="gmetric recovered"><div class="gm-icon"><HeartHandshake :size="18" /></div><div><span>已确认康复</span><strong>{{ data.recheckRecovered }}</strong><small>真实复诊回答</small></div></div>
        <div class="gmetric recurred"><div class="gm-icon"><RotateCcw :size="18" /></div><div><span>复发返修</span><strong>{{ data.recheckRecurred }}</strong><small>{{ data.recurrenceOpen }} 单返修未闭环</small></div></div>
      </div>

      <div class="guardian-grid">
        <section class="guardian-panel sla-panel">
          <header class="gp-head">
            <div class="gp-icon sla"><TimerReset :size="22" /></div>
            <div><p class="gp-kicker">THE TABLE STAKES · 别人有的</p><h3>SLA 时限守卫</h3><p>接单倒计时从提交起算到首次派单；处理倒计时从提交起算到完成维修。待验收由报修人决定，计时暂停，不把用户等待算作技师超时。</p></div>
            <span class="gp-count"><strong>{{ activeSla.length }}</strong> 单计时</span>
          </header>
          <div v-if="!data.slaTickets.length" class="gp-empty"><CircleCheck :size="25" /><strong>当前没有需要计时的工单</strong><p>闭环后的复诊状态仍在右侧持续守候。</p></div>
          <div v-else class="sla-list">
            <router-link v-for="t in data.slaTickets" :key="t.ticketId" :to="`/tickets/${t.ticketId}`" class="sla-row" :class="[t.state.toLowerCase(), `urg-${t.urgency.toLowerCase()}`]">
              <div class="sla-signal"><i></i><b>{{ t.state === 'OVERDUE' ? '!' : t.state === 'DUE_SOON' ? '!' : t.state === 'PAUSED' ? 'Ⅱ' : '✓' }}</b></div>
              <div class="sla-main">
                <div class="sla-title"><span class="u-pill" :class="`urg-${t.urgency.toLowerCase()}`">{{ t.urgency === 'CRITICAL' ? '紧急' : t.urgency === 'HIGH' ? '高' : t.urgency === 'NORMAL' ? '普通' : '低' }}</span><h4>{{ t.title }}</h4></div>
                <div class="sla-meta"><span>{{ t.ticketNo }}</span><i></i><span>{{ t.locationName || '地点待确认' }}</span><i></i><span>{{ t.assigneeName || '等待分配技师' }} · {{ t.phase }}</span></div>
              </div>
              <div class="sla-clock"><small>{{ stateText[t.state] }}</small><strong>{{ t.state === 'PAUSED' ? '计时暂停' : t.state === 'ON_TRACK' ? '尚有 ' + formatSlaSpan(t.remainingMinutes) : remainingLabel(t) }}</strong><span>目标 {{ formatMinutes(t.windowMinutes) }} · {{ formatDateTime(t.dueAt) }} 截止</span></div>
              <ArrowRight :size="16" class="sla-arrow" />
            </router-link>
          </div>
          <footer class="policy-note"><ShieldCheck :size="13" /><span>{{ data.policyNote }}</span></footer>
        </section>

        <section class="guardian-panel recheck-panel">
          <header class="gp-head">
            <div class="gp-icon recheck"><HeartPulse :size="22" /></div>
            <div><p class="gp-kicker">THE EXTRA MILE · 别人没有的</p><h3>回声复诊 · 复发守护</h3><p>验收不是句号。24小时后的复诊，把“修好了”交给时间再确认一次；说复发不是投诉，是让系统比上次更懂。</p></div>
            <span class="game"><b>{{ data.recoveryRate }}%</b><small>真实康复率</small></span>
          </header>
          <div class="recheck-summary">
            <div><span>闭环总数</span><strong>{{ data.recheckTotal }}</strong></div><i></i>
            <div class="pending"><span>待复诊</span><strong>{{ data.recheckPending }}</strong></div><i></i>
            <div class="recovered"><span>确认康复</span><strong>{{ data.recheckRecovered }}</strong></div><i></i>
            <div class="recurred"><span>复发返修</span><strong>{{ data.recheckRecurred }}</strong></div>
          </div>
          <p class="rate-definition"><Sparkles :size="11" />康复率 = 已回应复诊中确认康复的比例；只统计真实回答，不把未回应当作康复，也不以满意度冒充康复率。</p>
          <div class="recheck-list">
            <article v-for="r in data.rechecks" :key="r.id" class="recheck-row" :class="r.status.toLowerCase()">
              <div class="rc-rail"><span class="rc-node"></span></div>
              <div class="rc-main">
                <div class="rc-top"><span class="rc-status" :class="r.status.toLowerCase()"><CircleCheck v-if="r.status === 'RECOVERED'" :size="12" /><RotateCcw v-else-if="r.status === 'RECURRED'" :size="12" /><Clock3 v-else :size="12" />{{ outcomeText[r.status] }}</span><router-link :to="`/tickets/${r.ticketId}`" class="rc-ticket">{{ r.ticketNo }}<ArrowRight :size="12" /></router-link><span v-if="r.overdue" class="rc-overdue">复诊已到期</span><span class="rc-due">{{ r.status === 'PENDING' ? '计划 ' + formatDateTime(r.dueAt) : '回应 ' + formatDateTime(r.respondedAt) }}</span></div>
                <h4>{{ r.title }}</h4>
                <div class="rc-meta"><span>{{ r.categoryName }} · {{ r.locationName }}</span><span>原维修 {{ r.assigneeName || '未记录' }}</span><span v-if="r.satisfaction">{{ r.satisfaction }} 星验收</span></div>
                <p v-if="r.note" class="rc-note">“{{ r.note }}”</p>
                <div v-if="r.status === 'RECURRED'" class="rc-recur-line"><RotateCcw :size="15" /><span>已自动生成高优先级关联返修票</span><router-link v-if="r.followupTicketId" :to="`/tickets/${r.followupTicketId}`">{{ r.followupTicketNo || ('返修票 #' + r.followupTicketId) }}<ArrowRight :size="13" /></router-link><span class="rc-lineage">原单 {{ r.ticketNo }} → 返修 {{ r.followupTicketNo }}</span></div>
                <div v-if="r.status === 'RECOVERED'" class="rc-ok-line"><HeartHandshake :size="13" />这次修复经住了时间，这条康复记录会成为同类工单可参考的真实回声。</div>
              </div>
            </article>
          </div>
        </section>
      </div>
    </template>
  </div>
</template>

<style scoped>
.guardian-page { --ink-g:#173d33; --gold:#e0ad61; }
.guardian-eyebrow { display: inline-flex; align-items: center; gap: 5px; margin-bottom: 5px; color: #a26f2e; font-size: 9.5px; font-weight: 700; letter-spacing: .13em; }
.guardian-hero { position: relative; display: flex; align-items: center; gap: 19px; padding: 22px 24px; overflow: hidden; color: #eff7ea; background: radial-gradient(ellipse at 88% -10%, rgba(222,164,86,.28), transparent 40%), linear-gradient(135deg,#0e3029,#17483b 56%,#12392f); border-radius: 19px; box-shadow: 0 11px 26px rgba(17,56,46,.13); }
.guardian-hero::after { content: ''; position: absolute; right: 10%; top: -90px; width: 350px; height: 350px; border: 1px solid rgba(248,213,154,.08); border-radius: 50%; box-shadow: 0 0 0 30px rgba(248,213,154,.03), 0 0 0 60px rgba(248,213,154,.03); pointer-events: none; }
.hero-shield { position: relative; flex-shrink: 0; width: 82px; height: 82px; display: grid; place-items: center; color: #ffe4a9; border: 1px solid rgba(235,189,116,.5); background: rgba(247,205,136,.08); border-radius: 24px 24px 24px 8px; }
.hero-shield i { position: absolute; inset: -8px; border: 1px solid rgba(232,185,112,.19); border-radius: 29px 29px 29px 13px; }
.hero-shield i:nth-child(2) { inset: -15px; opacity: .5; }
.hero-shield svg { position: absolute; right: 5px; bottom: 5px; opacity: .4; }
.hero-shield span { font-family: var(--font-serif); font-size: 13px; font-weight: 700; line-height: 1.45; text-align: center; letter-spacing: .1em; }
.hero-copy { position: relative; z-index: 1; flex: 1; min-width: 0; }
.hero-kicker { display: flex; align-items: center; gap: 5px; color: #e7bf7f; font-size: 9px; letter-spacing: .06em; }
.hero-copy h2 { margin-top: 4px; color: #fff7e5; font-family: var(--font-serif); font-size: 25px; font-weight: 700; line-height: 1.48; }
.hero-copy h2 em { color: #f2cd8d; font-style: normal; }
.hero-copy > p:last-child { margin-top: 6px; color: #c0d7ca; font-size: 11px; line-height: 1.78; }
.hero-copy > p strong { color: #ffe1a8; font-weight: 700; }
.hero-stamp { position: relative; z-index: 1; flex-shrink: 0; display: flex; flex-direction: column; align-items: flex-end; gap: 2px; padding: 8px 0 8px 16px; border-left: 1px solid rgba(234,200,139,.23); color: #a6c7b5; font-size: 9px; }
.hero-stamp strong { color: #efd6a1; font-family: var(--font-mono); font-size: 11px; font-weight: 500; }
.hero-stamp span { color: #8bb09e; font-size: 8px; }
.guardian-metrics.six { display: grid; grid-template-columns: repeat(6, minmax(0,1fr)); gap: 9px; margin-top: 14px; }
.gmetric { display: flex; align-items: center; gap: 8px; padding: 12px 11px; background: #fffdf8; border: 1px solid #e5e3d7; border-radius: 11px; box-shadow: 0 3px 8px rgba(48,63,48,.035); min-width: 0; }
.gm-icon { flex-shrink: 0; width: 32px; height: 32px; display: grid; place-items: center; border-radius: 9px; background: #eef3e9; color: #547c6c; }
.gmetric > div:last-child { min-width: 0; display: grid; grid-template-columns: auto 1fr; align-items: baseline; column-gap: 5px; }
.gmetric span { grid-column: 1 / -1; color: #797f70; font-size: 9px; font-weight: 600; }
.gmetric strong { color: #2c4e40; font-family: var(--font-serif); font-size: 23px; line-height: 1.2; }
.gmetric small { color: #9c9e8d; font-size: 8px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.gmetric.overdue { border-color: #f0c9bc; background: #fff7f2; } .gmetric.overdue .gm-icon { color: #a63f2e; background: #fbe1d8; } .gmetric.overdue strong { color: #a33c2b; }
.gmetric.soon { border-color: #ecdcb7; background: #fffcf2; } .gmetric.soon .gm-icon { color: #9b6926; background: #f8ebcd; } .gmetric.soon strong { color: #97631e; }
.gmetric.ontrack .gm-icon { color: #2e826d; background: #dff1e8; } .gmetric.ontrack strong { color: #27715e; }
.gmetric.pending { border-color: #d4dfb8; background: #fbfdf3; } .gmetric.pending .gm-icon { color: #6e8428; background: #eef3d6; }
.gmetric.recovered .gm-icon { color: #37775e; background: #e1f1e5; }
.gmetric.recurred { border-color: #efd7ca; } .gmetric.recurred .gm-icon { color: #9c5b42; background: #fae7dc; }
.guardian-grid { display: grid; grid-template-columns: minmax(0,1.07fr) minmax(0,.93fr); gap: 14px; margin-top: 14px; align-items: start; }
.guardian-panel { min-width: 0; padding: 17px 17px 13px; background: #fffdf8; border: 1px solid #e1e4d8; border-radius: 15px; box-shadow: 0 5px 14px rgba(44,67,51,.045); }
.gp-head { display: flex; align-items: flex-start; gap: 9px; padding-bottom: 12px; border-bottom: 1px solid #e9e9dc; }
.gp-icon { flex-shrink: 0; width: 37px; height: 37px; display: grid; place-items: center; border-radius: 10px; }
.gp-icon.sla { color: #287663; background: #dff1e8; } .gp-icon.recheck { color: #9a6730; background: #f7e8c8; }
.gp-head > div:nth-child(2) { flex: 1; min-width: 0; }
.gp-kicker { color: #a38454; font-size: 7.5px; font-weight: 700; letter-spacing: .12em; }
.gp-head h3 { color: #224c3d; font-family: var(--font-serif); font-size: 20px; line-height: 1.4; }
.gp-head p:last-child { margin-top: 3px; color: #818b7d; font-size: 9.5px; line-height: 1.72; }
.gp-count { flex-shrink: 0; padding: 4px 7px; color: #2e705c; background: #e9f4eb; border-radius: 6px; font-size: 9px; white-space: nowrap; } .gp-count strong { font-family: var(--font-serif); font-size: 15px; margin-right: 2px; }
.game { flex-shrink: 0; display: flex; flex-direction: column; align-items: flex-end; } .game b { color: #92612e; font-family: var(--font-serif); font-size: 22px; line-height: 1.1; } .game small { color: #9b917d; font-size: 8px; white-space: nowrap; }
.sla-list { display: flex; flex-direction: column; gap: 7px; margin-top: 11px; }
.sla-row { display: flex; align-items: center; gap: 8px; padding: 9px 9px 9px 8px; color: #294b3e; text-decoration: none; background: #fbfdf8; border: 1px solid #dce8da; border-radius: 10px; transition: transform .16s, box-shadow .16s, border-color .16s; }
.sla-row:hover { transform: translateX(2px); box-shadow: 0 4px 11px rgba(38,81,62,.09); border-color: #b8d0bd; text-decoration: none; }
.sla-row.overdue { background: linear-gradient(100deg,#fff4ef,#fffaf4); border-color: #f0c3b3; } .sla-row.due_soon { background: #fffcf1; border-color: #ecdaac; } .sla-row.paused { opacity: .82; background: #faf9f1; border-color: #e5e1cf; }
.sla-signal { flex-shrink: 0; width: 26px; height: 26px; display: grid; place-items: center; border-radius: 50%; background: #dcefe4; color: #2e7966; font-family: var(--font-mono); font-size: 12px; }
.sla-row.overdue .sla-signal { color: #fff7ec; background: #c15b46; } .sla-row.due_soon .sla-signal { color: #97601f; background: #f4e1b5; } .sla-row.paused .sla-signal { color: #8a8e7c; background: #eae9db; font-size: 11px; }
.sla-main { flex: 1; min-width: 0; }
.sla-title { display: flex; align-items: center; gap: 5px; } .sla-title h4 { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: #294d3f; font-family: var(--font-serif); font-size: 13px; font-weight: 700; }
.u-pill { flex-shrink: 0; padding: 0 4px; border-radius: 3px; font-size: 8px; font-weight: 650; line-height: 1.65; }
.u-pill.urg-critical { color: #fff7f2; background: #b15340; } .u-pill.urg-high { color: #95561b; background: #f8e4bb; } .u-pill.urg-normal { color: #3b6d5d; background: #e2efea; } .u-pill.urg-low { color: #777965; background: #eeeedf; }
.sla-meta { display: flex; flex-wrap: wrap; align-items: center; gap: 4px; margin-top: 3px; color: #8d9685; font-size: 8.5px; line-height: 1.5; } .sla-meta i { width: 2px; height: 2px; border-radius: 50%; background: #b6b9a8; }
.sla-clock { flex-shrink: 0; display: flex; flex-direction: column; align-items: flex-end; max-width: 155px; text-align: right; }
.sla-clock small { font-size: 8px; font-weight: 650; color: #5a8875; } .sla-clock strong { font-size: 11px; font-weight: 700; color: #376a57; margin-top: 1px; } .sla-clock span { color: #a0a18e; font-size: 7.5px; margin-top: 2px; white-space: nowrap; }
.sla-row.overdue .sla-clock small, .sla-row.overdue .sla-clock strong { color: #a94834; } .sla-row.due_soon .sla-clock small, .sla-row.due_soon .sla-clock strong { color: #98651f; } .sla-row.paused .sla-clock strong { color: #8c8f7e; }
.sla-arrow { flex-shrink: 0; color: #aebba9; } .sla-row.overdue .sla-arrow { color: #c78472; }
.policy-note { display: flex; align-items: flex-start; gap: 4px; margin-top: 11px; padding-top: 8px; border-top: 1px dashed #e1e4d5; color: #939884; font-size: 8.5px; line-height: 1.7; } .policy-note svg { flex-shrink: 0; margin-top: 1px; color: #669783; }
.gp-empty { display: flex; flex-direction: column; align-items: center; gap: 3px; padding: 30px 10px; color: #78988b; } .gp-empty strong { font-family: var(--font-serif); font-size: 14px; } .gp-empty p { color: #949d8f; font-size: 10px; }
.recheck-panel { background: linear-gradient(165deg,#fffdf7,#fcfaf0); }
.recheck-summary { display: flex; align-items: stretch; gap: 6px; justify-content: space-between; margin-top: 12px; padding: 10px 12px; background: #f5f7e8; border: 1px solid #dfe5c8; border-radius: 10px; } .recheck-summary div { flex: 1; display: flex; flex-direction: column; align-items: center; gap: 1px; } .recheck-summary span { color: #818a70; font-size: 8px; } .recheck-summary strong { color: #43645a; font-family: var(--font-serif); font-size: 21px; line-height: 1.2; } .recheck-summary i { width: 1px; background: #dce3c9; } .recheck-summary .recovered strong { color: #2e7c64; } .recheck-summary .recurred strong { color: #a2593d; } .recheck-summary .pending strong { color: #8e732b; }
.rate-definition { display: flex; align-items: flex-start; gap: 4px; margin-top: 7px; color: #999a84; font-size: 8.5px; line-height: 1.65; } .rate-definition svg { flex-shrink: 0; margin-top: 1px; color: #c19453; }
.recheck-list { display: flex; flex-direction: column; gap: 8px; margin-top: 11px; }
.recheck-row { display: flex; gap: 7px; }
.rc-rail { position: relative; flex-shrink: 0; width: 15px; display: flex; justify-content: center; } .rc-rail::before { content: ''; position: absolute; top: 11px; bottom: -16px; width: 1px; background: #e1e4cf; } .recheck-row:last-child .rc-rail::before { display: none; } .rc-node { position: relative; z-index: 1; width: 8px; height: 8px; margin-top: 7px; border: 2px solid #fffdf7; border-radius: 50%; background: #c7a264; box-shadow: 0 0 0 1px #dabd88; } .recheck-row.recovered .rc-node { background: #48937d; box-shadow: 0 0 0 1px #8bc4ab; } .recheck-row.recurred .rc-node { background: #c47759; box-shadow: 0 0 0 1px #df9b80; }
.rc-main { flex: 1; min-width: 0; padding: 8px 10px 9px; border-radius: 9px; border: 1px solid #e7e2c8; background: #fffce9; } .recheck-row.recovered .rc-main { background: #f8fcf4; border-color: #dbe8d4; } .recheck-row.recurred .rc-main { background: #fff8f0; border-color: #efd6bf; }
.rc-top { display: flex; align-items: center; flex-wrap: wrap; gap: 4px 6px; }
.rc-status { display: inline-flex; align-items: center; gap: 2px; padding: 1px 5px; border-radius: 4px; color: #8a6e2e; background: #f4e9c8; font-size: 8px; font-weight: 700; } .rc-status.recovered { color: #286e58; background: #dff1e6; } .rc-status.recurred { color: #a04e36; background: #fae1d6; }
.rc-ticket { display: inline-flex; align-items: center; gap: 2px; color: #416f60; font-family: var(--font-mono); font-size: 8.5px; font-weight: 650; text-decoration: none; } .rc-ticket:hover { text-decoration: underline; }
.rc-overdue { padding: 1px 5px; color: #9a573f; background: #faece2; border-radius: 4px; font-size: 7.5px; font-weight: 600; } .rc-due { margin-left: auto; color: #9d9d87; font-size: 8px; }
.rc-main h4 { margin-top: 4px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: #375648; font-family: var(--font-serif); font-size: 12.5px; font-weight: 700; }
.rc-meta { display: flex; flex-wrap: wrap; gap: 3px 8px; margin-top: 3px; color: #939983; font-size: 8.5px; }
.rc-note { margin-top: 6px; padding-left: 7px; border-left: 2px solid #d3b073; color: #62664f; font-family: var(--font-serif); font-size: 11px; line-height: 1.7; } .recheck-row.recurred .rc-note { border-color: #d89070; color: #815a49; }
.rc-recur-line { display: flex; align-items: center; flex-wrap: wrap; gap: 4px 5px; margin-top: 7px; padding: 6px 7px; color: #965337; background: #fbeadc; border-radius: 6px; font-size: 9px; line-height: 1.55; } .rc-recur-line > svg { flex-shrink: 0; } .rc-recur-line a { display: inline-flex; align-items: center; gap: 2px; color: #864628; font-weight: 700; text-decoration: underline; text-underline-offset: 2px; } .rc-lineage { color: #ad7860; font-family: var(--font-mono); font-size: 8px; margin-left: auto; }
.rc-ok-line { display: flex; align-items: flex-start; gap: 4px; margin-top: 6px; color: #719283; font-size: 8.5px; line-height: 1.6; } .rc-ok-line svg { flex-shrink: 0; margin-top: 1px; }
.guardian-loading { padding: 45px; text-align: center; color: #71897c; font-size: 12px; } .guardian-skel { height: 175px; margin-bottom: 14px; border-radius: 18px; background: linear-gradient(110deg,#dce9e0,#f1f3e8,#dce9e0); background-size: 200% 100%; animation: shimmer 1.8s linear infinite; } .guardian-skel.small { height: 82px; } .guardian-loading p { display: flex; align-items: center; justify-content: center; gap: 5px; }
.guardian-error { display: flex; align-items: center; gap: 10px; padding: 20px; color: #985740; } .guardian-error > div { flex: 1; } .guardian-error strong { display: block; font-size: 14px; } .guardian-error p { margin-top: 3px; font-size: 11px; }
@keyframes shimmer { to { background-position: -200% 0; } }
@media (max-width: 1150px) { .guardian-metrics.six { grid-template-columns: repeat(3, minmax(0,1fr)); } .guardian-grid { grid-template-columns: 1fr; } .hero-stamp { display: none; } }
@media (max-width: 700px) { .guardian-hero { align-items: flex-start; padding: 17px 15px; gap: 11px; } .hero-shield { width: 50px; height: 50px; border-radius: 14px 14px 14px 5px; } .hero-shield span { font-size: 10px; } .hero-shield svg { width: 19px; } .hero-copy h2 { font-size: 20px; } .guardian-metrics.six { grid-template-columns: repeat(2, minmax(0,1fr)); } .sla-clock { max-width: 98px; } .sla-clock span { display: none; } .sla-meta { font-size: 8px; } .gp-count { display: none; } .rc-due { margin-left: 0; flex-basis: 100%; } .rc-lineage { margin-left: 0; flex-basis: 100%; } }
@media (prefers-reduced-motion: reduce) { .guardian-skel { animation: none; } }
</style>
