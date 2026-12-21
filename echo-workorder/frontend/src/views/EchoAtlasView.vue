<script setup>
import { computed, onMounted, ref } from 'vue'
import {
  ArrowRight,
  ChartColumn,
  Compass,
  Layers,
  RadioTower,
  RotateCw,
  Telescope,
  Wrench,
} from 'lucide-vue-next'
import EchoAtlas from '../components/EchoAtlas.vue'
import { statsApi } from '../api'
import { useToastStore } from '../stores/toast'

const toast = useToastStore()
const atlas = ref(null)
const loading = ref(true)
const refreshing = ref(false)
const error = ref('')
const updatedAt = ref('')

const activeSites = computed(() => (atlas.value?.sites || []).filter((s) => Number(s.openCount) > 0).length)
const quietSites = computed(() => (atlas.value?.sites || []).filter((s) => Number(s.reportTotal) > 0 && Number(s.openCount) === 0).length)
const strongest = computed(() => {
  const sites = [...(atlas.value?.sites || [])]
  sites.sort((a, b) => (b.reportTotal + b.resonanceCount + b.mergedCount * 2) - (a.reportTotal + a.resonanceCount + a.mergedCount * 2))
  return sites[0]
})

async function load(showToast = false) {
  if (showToast) refreshing.value = true
  else loading.value = true
  error.value = ''
  try {
    atlas.value = await statsApi.atlas()
    updatedAt.value = new Date()
    if (showToast) toast.success('回声星图已刷新')
  } catch (e) {
    error.value = e.message || '回声星图暂时没有加载出来'
  } finally {
    loading.value = false
    refreshing.value = false
  }
}

onMounted(() => load())
</script>

<template>
  <div class="page-wrap atlas-page">
    <header class="page-head atlas-page-head">
      <div>
        <p class="atlas-eyebrow"><Telescope :size="14" :stroke-width="1.8" />ECHO ATLAS · 调度员的校园声场观测台</p>
        <h1 class="page-title">回声星图</h1>
        <p class="page-sub">不必先翻表格：哪座楼正在等师傅、哪里的回声在叠加、谁在安静地作证，一眼就能听见，再点进去处理。</p>
      </div>
      <div class="page-actions">
        <button class="btn btn-secondary" type="button" :disabled="refreshing || loading" @click="load(true)">
          <RotateCw :size="16" :class="{ spin: refreshing }" />{{ refreshing ? '正在听…' : '刷新声场' }}
        </button>
        <router-link to="/dispatch" class="btn btn-primary"><Wrench :size="16" />回到工单调度</router-link>
      </div>
    </header>

    <div v-if="loading" class="atlas-loading panel">
      <div class="skeleton" style="width: 30%; height: 16px;"></div>
      <div class="skeleton" style="width: 62%; height: 32px; margin-top: 14px;"></div>
      <div class="skeleton" style="width: 100%; height: 420px; margin-top: 24px; border-radius: 17px;"></div>
    </div>

    <div v-else-if="error" class="panel atlas-error">
      <Compass :size="36" :stroke-width="1.5" />
      <h2>星图暂时起了雾</h2>
      <p>{{ error }}</p>
      <button class="btn btn-secondary" type="button" @click="load()">再观测一次</button>
    </div>

    <template v-else-if="atlas">
      <div class="atlas-onboard">
        <div><span class="onboard-num">01</span><div><strong><Layers :size="15" />金色光点 = 有回声加成</strong><p>并单或共鸣过的地方会镀上琥珀金；数字是该楼报告份数＋共鸣声数。</p></div></div>
        <div><span class="onboard-num">02</span><div><strong><RadioTower :size="15" />呼吸环 = 还在办理</strong><p>{{ activeSites }} 个地点仍有工单在办，{{ quietSites }} 个地点已有回声沉淀；这些都来自实时工单。</p></div></div>
        <div><span class="onboard-num">03</span><div><strong><Compass :size="15" />点一下楼栋 = 听见现场</strong><p>点击星图中的楼名，右侧立刻切到该楼声量构成与真实工单，可直接进入详情处理。</p></div></div>
      </div>

      <EchoAtlas :atlas="atlas" />

      <div class="atlas-action-row">
        <div class="atlas-pulse-note">
          <span class="pulse-dot"></span>
          <p v-if="strongest"><strong>此刻声场最强：{{ strongest.building }}</strong> · {{ strongest.reportTotal }} 份报告、{{ strongest.resonanceCount }} 声共鸣、{{ strongest.openCount }} 张在办；数据更新于 {{ atlas.generatedAt }}。</p>
        </div>
        <div class="atlas-links">
          <router-link to="/insights?brief=1" class="atlas-link primary"><span>把看到的声场交接给下一班</span><strong>生成值班交接简报 <ArrowRight :size="15" /></strong></router-link>
          <router-link to="/insights" class="atlas-link"><span>继续看趋势、类别与团队负载</span><strong>打开运行分析 <ChartColumn :size="15" /></strong></router-link>
        </div>
      </div>
    </template>
  </div>
</template>

<style scoped>
.atlas-page { max-width: 1420px; }
.atlas-page-head { align-items: flex-end; }
.atlas-eyebrow { display: inline-flex; align-items: center; gap: 6px; margin-bottom: 6px; color: var(--amber-deep); font-size: 11px; font-weight: 700; letter-spacing: .11em; }
.atlas-page .page-actions { padding-bottom: 5px; }
.atlas-page .page-actions .btn { min-height: 39px; font-size: 12.5px; text-decoration: none; }
.atlas-onboard { display: grid; grid-template-columns: repeat(3, 1fr); gap: 9px; margin-bottom: 15px; }
.atlas-onboard > div { display: flex; align-items: flex-start; gap: 9px; padding: 11px 13px; border: 1px solid #ded7c5; border-radius: 12px; background: #fdfbf4; }
.onboard-num { flex-shrink: 0; display: grid; place-items: center; width: 25px; height: 25px; border-radius: 7px; color: #8d5c23; background: #f4e6ce; font-family: Consolas, monospace; font-size: 9px; font-weight: 700; }
.atlas-onboard strong { display: flex; align-items: center; gap: 4px; color: #365449; font-size: 11.5px; line-height: 1.5; }
.atlas-onboard p { margin-top: 3px; color: #858b7d; font-size: 10px; line-height: 1.7; }
.atlas-loading { padding: 27px; }
.atlas-error { display: flex; flex-direction: column; align-items: center; gap: 9px; padding: 45px; color: #9a7a54; text-align: center; }
.atlas-error h2 { color: var(--ink); font-family: var(--font-serif); font-size: 26px; }
.atlas-error p { color: var(--muted); font-size: 13px; }
.atlas-action-row { display: flex; align-items: center; justify-content: space-between; gap: 17px; margin-top: 3px; padding: 14px 16px; border: 1px solid #ddd6c4; border-radius: 15px; background: #faf7ee; }
.atlas-pulse-note { display: flex; align-items: center; gap: 8px; min-width: 0; }
.pulse-dot { flex-shrink: 0; width: 7px; height: 7px; border-radius: 50%; background: #d9994d; box-shadow: 0 0 0 4px rgba(216, 138, 55, .14); }
.atlas-pulse-note p { color: #7b8174; font-size: 11px; line-height: 1.7; }
.atlas-pulse-note strong { color: #486154; font-weight: 650; }
.atlas-links { display: flex; flex-shrink: 0; gap: 8px; }
.atlas-link { display: flex; flex-direction: column; gap: 1px; padding: 9px 12px; border: 1px solid #ded4c1; border-radius: 10px; background: #fffdf8; text-decoration: none; transition: border-color .2s, transform .2s, box-shadow .2s; }
.atlas-link span { color: #948b78; font-size: 9px; line-height: 1.4; }
.atlas-link strong { display: inline-flex; align-items: center; gap: 5px; color: #3d6555; font-size: 11px; font-weight: 700; }
.atlas-link:hover { border-color: #d5ab74; transform: translateY(-1px); box-shadow: 0 5px 12px rgba(84, 71, 45, .08); }
.atlas-link.primary { background: #fff8e9; border-color: #e6cc9f; }
.atlas-link.primary strong { color: #8b5b21; }
@media (max-width: 1120px) { .atlas-action-row { align-items: flex-start; flex-direction: column; } .atlas-links { flex-wrap: wrap; } }
@media (max-width: 760px) { .atlas-page-head { align-items: flex-start; } .atlas-onboard { grid-template-columns: 1fr; } .atlas-links { flex-direction: column; width: 100%; } }
</style>
