<script setup>
import { computed, ref, watch } from 'vue'
import {
  ArrowUpRight,
  AudioWaveform,
  Compass,
  Layers,
  MapPin,
  RadioTower,
  Telescope,
} from 'lucide-vue-next'
import StatusBadge from './StatusBadge.vue'

const props = defineProps({
  atlas: { type: Object, default: null },
})

// 示意声场坐标（非真实地理底图）：每座楼是一个星群，每个光点都由真实数据驱动。
const layout = {
  '第一教学楼': { x: 148, y: 112, code: 'A1' },
  '第二教学楼': { x: 116, y: 278, code: 'A2' },
  '第三教学楼': { x: 318, y: 354, code: 'A3' },
  '图书馆': { x: 368, y: 205, code: 'C1' },
  '实验楼': { x: 490, y: 110, code: 'L1' },
  '艺术楼': { x: 593, y: 68, code: 'A4' },
  '综合楼': { x: 676, y: 202, code: 'H1' },
  '学生公寓3号楼': { x: 716, y: 104, code: 'D3' },
  '第一食堂': { x: 535, y: 310, code: 'F1' },
  '体育馆': { x: 724, y: 332, code: 'G1' },
}

const links = [
  ['第一教学楼', '图书馆'], ['第二教学楼', '图书馆'], ['实验楼', '图书馆'],
  ['图书馆', '综合楼'], ['艺术楼', '综合楼'], ['综合楼', '学生公寓3号楼'],
  ['图书馆', '第一食堂'], ['第一食堂', '体育馆'], ['第三教学楼', '第一食堂'],
]

const buildings = computed(() => {
  const grouped = new Map()
  for (const site of props.atlas?.sites || []) {
    const pos = layout[site.building] || { x: 415, y: 215, code: 'E' }
    if (!grouped.has(site.building)) {
      grouped.set(site.building, {
        name: site.building, ...pos, sites: [],
        reportTotal: 0, openCount: 0, closedCount: 0, mergedCount: 0, resonanceCount: 0, signalCount: 0,
      })
    }
    const b = grouped.get(site.building)
    b.sites.push(site)
    b.reportTotal += Number(site.reportTotal || 0)
    b.openCount += Number(site.openCount || 0)
    b.closedCount += Number(site.closedCount || 0)
    b.mergedCount += Number(site.mergedCount || 0)
    b.resonanceCount += Number(site.resonanceCount || 0)
    b.signalCount = b.reportTotal + b.resonanceCount
  }
  return Array.from(grouped.values()).map((b) => ({
    ...b,
    size: Math.round(31 + Math.min(35, Math.sqrt(b.signalCount) * 12 + (b.mergedCount + b.resonanceCount) * 2)),
    hasEcho: b.mergedCount > 0 || b.resonanceCount > 0,
    hasOpen: b.openCount > 0,
  }))
})

const orderedBuildings = computed(() => [...buildings.value].sort((a, b) => {
  // 绘制时把大节点放后面，避免被小节点遮挡标签；交互顺序仍按校名。
  return a.signalCount - b.signalCount
}))
const byName = computed(() => new Map(buildings.value.map((b) => [b.name, b])))

const selectedName = ref('')
watch(buildings, (list) => {
  if (!list.length) return
  if (selectedName.value && list.some((b) => b.name === selectedName.value)) return
  const strongest = [...list].sort((a, b) => (b.mergedCount + b.resonanceCount) - (a.mergedCount + a.resonanceCount) || b.signalCount - a.signalCount)[0]
  selectedName.value = strongest.name
}, { immediate: true })

const selected = computed(() => byName.value.get(selectedName.value) || buildings.value[0] || null)
const selectedThreads = computed(() => {
  if (!selected.value) return []
  const ids = new Set(selected.value.sites.map((s) => Number(s.locationId)))
  return (props.atlas?.threads || []).filter((t) => ids.has(Number(t.locationId)))
})
const signalTotal = computed(() => Number(props.atlas?.totalReports || 0) + Number(props.atlas?.totalResonances || 0))

const linkPaths = computed(() => links.map(([from, to]) => {
  const a = byName.value.get(from)
  const b = byName.value.get(to)
  if (!a || !b) return null
  const bend = (b.x - a.x) * 0.07
  return {
    key: `${from}-${to}`,
    d: `M ${a.x} ${a.y} Q ${(a.x + b.x) / 2} ${(a.y + b.y) / 2 - bend} ${b.x} ${b.y}`,
    lit: selectedName.value === from || selectedName.value === to,
  }
}).filter(Boolean))

function pick(building) {
  selectedName.value = building.name
}
</script>

<template>
  <section v-if="atlas" class="echo-atlas" aria-labelledby="atlas-title">
    <div class="atlas-stars" aria-hidden="true"></div>
    <header class="atlas-head">
      <div class="atlas-heading">
        <p class="atlas-kicker"><Compass :size="14" :stroke-width="1.8" />校园回声星图 · ECHO ATLAS</p>
        <h2 id="atlas-title">把校园的每一次报修，听成一片会起伏的声场。</h2>
        <p class="atlas-sub">每个光点是一座楼此刻积累的真实回声：报告、并单与共鸣越多，光圈越亮；仍有工单在办的楼，会持续呼吸。点击任意一座楼，听听那里正在发生什么。</p>
      </div>
      <div class="atlas-totals" aria-label="声场总量">
        <div><strong>{{ signalTotal }}</strong><span>累计声量</span></div>
        <div><strong>{{ atlas.totalReports }}</strong><span>报告份数</span></div>
        <div><strong>{{ atlas.totalMerged }}</strong><span>已并单</span></div>
        <div class="warm"><strong>{{ atlas.totalResonances }}</strong><span>共鸣声</span></div>
      </div>
    </header>

    <div class="atlas-stage">
      <div class="atlas-map" role="group" aria-label="按楼栋汇总的回声声场示意">
        <svg class="atlas-paths" viewBox="0 0 830 430" aria-hidden="true" preserveAspectRatio="xMidYMid meet">
          <defs>
            <radialGradient id="atlas-haze" cx="43%" cy="47%" r="60%">
              <stop offset="0%" stop-color="#f0b56b" stop-opacity="0.16" />
              <stop offset="55%" stop-color="#4c9b85" stop-opacity="0.07" />
              <stop offset="100%" stop-color="#102d27" stop-opacity="0" />
            </radialGradient>
          </defs>
          <ellipse cx="400" cy="220" rx="380" ry="194" fill="url(#atlas-haze)" />
          <g class="atlas-contours">
            <circle cx="392" cy="208" r="84" /><circle cx="392" cy="208" r="154" /><circle cx="392" cy="208" r="234" /><circle cx="392" cy="208" r="326" />
            <ellipse cx="415" cy="215" rx="375" ry="190" />
            <path d="M 36 348 C 180 326, 220 282, 368 205 S 578 180, 802 126" />
            <path d="M 88 60 C 188 170, 248 300, 535 310 S 690 342, 792 364" />
          </g>
          <g class="atlas-links">
            <path v-for="link in linkPaths" :key="link.key" :d="link.d" :class="{ lit: link.lit }" />
          </g>
          <g class="atlas-fireflies">
            <circle cx="235" cy="86" r="1.2" /><circle cx="272" cy="182" r="1" /><circle cx="203" cy="222" r="1.25" />
            <circle cx="300" cy="300" r="1" /><circle cx="424" cy="298" r="1.15" /><circle cx="461" cy="164" r="1" />
            <circle cx="571" cy="154" r="1.25" /><circle cx="626" cy="286" r="1" /><circle cx="770" cy="232" r="1.2" />
            <circle cx="88" cy="192" r="1" /><circle cx="397" cy="69" r="1.05" /><circle cx="666" cy="125" r="1" />
            <circle cx="316" cy="118" r="1.1" /><circle cx="444" cy="384" r="1.1" /><circle cx="768" cy="398" r="1" />
          </g>
        </svg>

        <button
          v-for="building in orderedBuildings"
          :key="building.name"
          type="button"
          class="atlas-node"
          :class="{ selected: selected?.name === building.name, 'has-echo': building.hasEcho, 'has-open': building.hasOpen, quiet: !building.signalCount }"
          :style="{ left: `${building.x / 830 * 100}%`, top: `${building.y / 430 * 100}%`, '--node-size': `${building.size}px` }"
          :aria-label="`${building.name}：${building.signalCount} 声量，${building.openCount} 张在办工单`"
          :aria-pressed="selected?.name === building.name"
          @click="pick(building)"
        >
          <span class="node-orbit">
            <i v-if="building.hasOpen || building.hasEcho" class="node-ring ring-a"></i>
            <i v-if="building.hasOpen || building.hasEcho" class="node-ring ring-b"></i>
            <i v-if="building.hasEcho" class="node-halo"></i>
            <span class="node-core"><span class="node-code">{{ building.code }}</span><span class="node-number">{{ building.signalCount }}</span></span>
          </span>
          <span class="node-label">{{ building.name }}</span>
        </button>

        <div class="atlas-legend" aria-hidden="true">
          <span><i class="lg-report"></i>报告声量</span>
          <span><i class="lg-open"></i>仍在办理 · 呼吸光圈</span>
          <span><i class="lg-echo"></i>并单／共鸣加成</span>
        </div>
        <p class="atlas-note">示意声场 · 非地理底图　|　节点数字 = 该楼报告份数 + 共鸣声数</p>
      </div>

      <aside v-if="selected" class="atlas-inspector">
        <div class="inspector-top">
          <div>
            <p class="inspector-eyebrow"><Telescope :size="13" />正在听 · {{ selected.code }}</p>
            <h3>{{ selected.name }}</h3>
          </div>
          <div class="inspector-live" :class="{ active: selected.hasOpen }"><i></i>{{ selected.hasOpen ? '有声场活动' : '回声已沉淀' }}</div>
        </div>
        <p class="inspector-whisper">
          {{ selected.hasEcho ? '这里既有人重复报告，也有人安静地作证。回声正在叠加。' : selected.hasOpen ? '这里还有工单在办，声场仍在轻轻起伏。' : '这里的声音已被认真收好，沉淀为下一次的经验。' }}
        </p>
        <div class="inspector-numbers">
          <div><strong>{{ selected.signalCount }}</strong><span>累计声量</span></div>
          <div><strong>{{ selected.openCount }}</strong><span>当前在办</span></div>
          <div><strong>{{ selected.resonanceCount }}</strong><span>共鸣回声</span></div>
          <div><strong>{{ selected.closedCount }}</strong><span>已闭环</span></div>
        </div>
        <div class="inspector-composition">
          <span><AudioWaveform :size="13" />{{ selected.reportTotal }} 份报告</span>
          <span><Layers :size="13" />{{ selected.mergedCount }} 张已并单</span>
          <span class="rose"><RadioTower :size="13" />{{ selected.resonanceCount }} 声共鸣</span>
        </div>
        <div class="threads-head"><span>这里的工单脉络</span><small>{{ selectedThreads.length }} 条</small></div>
        <div class="atlas-threads">
          <div v-if="!selectedThreads.length" class="atlas-empty">
            <MapPin :size="21" :stroke-width="1.5" />
            <span>这片声场还很安静。<br />下一张报修会让这里亮起第一个光点。</span>
          </div>
          <router-link v-for="item in selectedThreads" :key="item.id" :to="`/tickets/${item.id}`" class="atlas-thread">
            <div class="thread-top">
              <span class="thread-no">{{ item.ticketNo }}</span>
              <StatusBadge :status="item.status" />
            </div>
            <div class="thread-bottom">
              <span class="thread-title">{{ item.title }}</span>
              <span class="thread-signals">
                <span v-if="item.echoCount > 0" class="signal-chip echo"><Layers :size="11" />{{ item.echoCount }}</span>
                <span v-if="item.resonanceCount > 0" class="signal-chip rose"><RadioTower :size="11" />{{ item.resonanceCount }}</span>
                <ArrowUpRight :size="14" class="thread-arrow" />
              </span>
            </div>
          </router-link>
        </div>
        <p class="inspector-atlas-time">声场更新于 {{ atlas.generatedAt }} · 真实数据聚合</p>
      </aside>
    </div>
  </section>
</template>

<style scoped>
.echo-atlas {
  position: relative;
  overflow: hidden;
  margin: 0 0 20px;
  padding: 25px 27px 23px;
  color: #edf3e7;
  border-radius: 21px;
  border: 1px solid #2a5b4d;
  background:
    radial-gradient(ellipse at 34% 84%, rgba(51, 132, 111, 0.30), transparent 48%),
    radial-gradient(ellipse at 83% 15%, rgba(215, 144, 70, 0.17), transparent 38%),
    linear-gradient(135deg, #123a31 0%, #0d2c26 52%, #0a231f 100%);
  box-shadow: 0 20px 48px rgba(12, 42, 35, 0.19), inset 0 1px 0 rgba(239, 227, 190, 0.08);
  animation: atlasEnter 0.6s var(--ease) both;
}

@keyframes atlasEnter {
  from { opacity: 0; transform: translateY(8px); }
  to { opacity: 1; transform: translateY(0); }
}

.atlas-stars {
  position: absolute;
  inset: 0;
  pointer-events: none;
  opacity: 0.34;
  background-image:
    radial-gradient(circle at 20% 30%, rgba(255, 228, 173, 0.55) 0 0.7px, transparent 0.9px),
    radial-gradient(circle at 72% 64%, rgba(219, 240, 226, 0.45) 0 0.6px, transparent 0.8px);
  background-size: 53px 47px, 89px 73px;
  mask-image: linear-gradient(120deg, rgba(0, 0, 0, 0.1), #000 38%, rgba(0, 0, 0, 0.3));
}

.atlas-head {
  position: relative;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 22px;
  margin-bottom: 14px;
}

.atlas-heading { max-width: 660px; }

.atlas-kicker {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #f3bf76;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.11em;
  margin-bottom: 6px;
}

.atlas-heading h2 {
  color: #fff9e9;
  font-family: var(--font-serif);
  font-size: clamp(22px, 2.1vw, 29px);
  font-weight: 700;
  line-height: 1.4;
  letter-spacing: -0.02em;
  text-wrap: balance;
}

.atlas-sub {
  margin-top: 7px;
  color: #b8cfc3;
  font-size: 12px;
  line-height: 1.8;
  max-width: 620px;
}

.atlas-totals {
  flex-shrink: 0;
  display: flex;
  gap: 6px;
  padding-top: 3px;
}

.atlas-totals div {
  min-width: 62px;
  padding: 9px 10px 8px;
  text-align: center;
  border-radius: 11px;
  background: rgba(239, 242, 219, 0.06);
  border: 1px solid rgba(228, 234, 207, 0.13);
}

.atlas-totals strong {
  display: block;
  color: #ffe2ad;
  font-family: var(--font-serif);
  font-size: 25px;
  line-height: 1.1;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.atlas-totals span {
  display: block;
  margin-top: 3px;
  color: #a7c0b4;
  font-size: 9.5px;
  white-space: nowrap;
}

.atlas-totals .warm {
  background: rgba(220, 139, 68, 0.15);
  border-color: rgba(243, 188, 123, 0.27);
}
.atlas-totals .warm strong { color: #ffc982; }

.atlas-stage {
  position: relative;
  display: grid;
  grid-template-columns: minmax(0, 1.65fr) minmax(300px, 0.82fr);
  gap: 16px;
  align-items: stretch;
}

.atlas-map {
  position: relative;
  min-height: 405px;
  border-radius: 16px;
  overflow: hidden;
  background:
    radial-gradient(ellipse at 44% 48%, rgba(55, 125, 105, 0.25), transparent 58%),
    rgba(4, 26, 22, 0.31);
  border: 1px solid rgba(165, 207, 186, 0.1);
}

.atlas-paths {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}

.atlas-contours circle,
.atlas-contours ellipse,
.atlas-contours path {
  fill: none;
  stroke: rgba(168, 211, 188, 0.105);
  stroke-width: 1;
  vector-effect: non-scaling-stroke;
}

.atlas-contours ellipse { stroke-dasharray: 2 8; stroke: rgba(235, 192, 124, 0.22); }
.atlas-contours circle:nth-child(2) { stroke-dasharray: 1 7; }
.atlas-contours circle:nth-child(3) { stroke: rgba(240, 188, 115, 0.10); }
.atlas-contours path { stroke: rgba(240, 191, 121, 0.12); stroke-dasharray: 3 8; }

.atlas-links path {
  fill: none;
  stroke: rgba(201, 218, 194, 0.18);
  stroke-width: 1.2;
  stroke-dasharray: 2 5;
  stroke-linecap: round;
  transition: stroke 0.3s, stroke-width 0.3s;
}

.atlas-links path.lit {
  stroke: rgba(245, 188, 112, 0.67);
  stroke-width: 1.7;
  stroke-dasharray: 3 4;
}

.atlas-fireflies circle {
  fill: #f5d597;
  opacity: 0.46;
}

.atlas-node {
  position: absolute;
  z-index: 2;
  transform: translate(-50%, -50%);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 5px;
  padding: 0;
  background: transparent;
  border: 0;
  color: inherit;
  cursor: pointer;
  transition: transform 0.25s var(--ease), filter 0.25s;
}

.atlas-node:hover { transform: translate(-50%, -50%) scale(1.06); }
.atlas-node:focus-visible { outline: 1px solid #f5c27d; outline-offset: 5px; border-radius: 8px; }

.node-orbit {
  position: relative;
  width: var(--node-size);
  height: var(--node-size);
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.node-core {
  position: relative;
  z-index: 2;
  width: 100%;
  height: 100%;
  border-radius: 50%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #ecf5eb;
  background: radial-gradient(circle at 37% 29%, #519885, #236150 48%, #153e34 100%);
  border: 1px solid rgba(181, 224, 199, 0.32);
  box-shadow: 0 0 0 3px rgba(21, 60, 49, 0.34), 0 6px 14px rgba(0, 0, 0, 0.2);
  transition: box-shadow 0.25s, background 0.25s, border-color 0.25s;
}

.node-code {
  font-family: "SFMono-Regular", Consolas, monospace;
  font-size: 6.5px;
  line-height: 1;
  letter-spacing: 0.06em;
  color: rgba(226, 242, 225, 0.67);
}

.node-number {
  margin-top: 1px;
  font-family: var(--font-serif);
  font-size: calc(var(--node-size) * 0.34);
  font-weight: 700;
  line-height: 1.05;
  font-variant-numeric: tabular-nums;
}

.atlas-node.has-open .node-core {
  background: radial-gradient(circle at 37% 29%, #6ba48d, #2b6e5a 50%, #19483d 100%);
  border-color: rgba(221, 240, 195, 0.48);
}

.atlas-node.has-echo .node-core {
  color: #2b2b1e;
  background: radial-gradient(circle at 36% 27%, #ffe4ac, #e8aa5e 52%, #b16b2c 100%);
  border-color: rgba(255, 232, 180, 0.86);
  box-shadow: 0 0 0 3px rgba(170, 106, 39, 0.22), 0 0 22px rgba(237, 165, 82, 0.35);
}
.atlas-node.has-echo .node-code { color: rgba(92, 55, 18, 0.66); }

.atlas-node.selected .node-core {
  box-shadow: 0 0 0 3px rgba(255, 233, 179, 0.21), 0 0 0 5px rgba(243, 190, 113, 0.22), 0 0 25px rgba(247, 190, 105, 0.4);
  border-color: #ffedc5;
}

.node-ring {
  position: absolute;
  inset: -2px;
  border-radius: 50%;
  border: 1px solid rgba(243, 193, 121, 0.55);
  pointer-events: none;
  animation: nodeBreath 3.8s cubic-bezier(0.2, 0.6, 0.3, 1) infinite;
}
.node-ring.ring-b { animation-delay: 1.9s; opacity: 0.55; }

.atlas-node.has-echo .node-ring { border-color: rgba(255, 206, 140, 0.7); }
.atlas-node.quiet .node-ring { display: none; }

@keyframes nodeBreath {
  0% { transform: scale(0.92); opacity: 0.68; }
  70% { transform: scale(1.7); opacity: 0; }
  100% { transform: scale(1.7); opacity: 0; }
}

.node-halo {
  position: absolute;
  inset: -9px;
  border-radius: 50%;
  border: 1px dashed rgba(250, 201, 132, 0.28);
  animation: haloSpin 28s linear infinite;
  pointer-events: none;
}

@keyframes haloSpin { to { transform: rotate(360deg); } }

.atlas-node:not(.selected) .node-halo { inset: -6px; }

.node-label {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  color: #d3e1d1;
  font-size: 11px;
  font-weight: 600;
  line-height: 1.3;
  white-space: nowrap;
  text-shadow: 0 1px 4px #09271f;
  transition: color 0.25s;
}

.atlas-node.selected .node-label { color: #ffe1a8; }

.atlas-node.quiet .node-label { color: #9db8aa; font-weight: 500; }
.atlas-node.quiet .node-core { background: rgba(75, 119, 103, 0.42); border-color: rgba(153, 191, 170, 0.28); box-shadow: none; }
.atlas-node.quiet .node-number { color: #b0c6b6; }
.atlas-node.quiet .node-code { display: none; }

.atlas-legend {
  position: absolute;
  z-index: 3;
  left: 14px;
  bottom: 33px;
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 12px;
  color: #a9c3b4;
  font-size: 9px;
  line-height: 1.5;
}

.atlas-legend span { display: inline-flex; align-items: center; gap: 4px; white-space: nowrap; }
.atlas-legend i { display: inline-block; width: 7px; height: 7px; border-radius: 50%; }
.lg-report { background: #5c9c87; }
.lg-open { border: 1px solid #e9b067; background: transparent; box-shadow: 0 0 0 2px rgba(233, 176, 103, 0.17); }
.lg-echo { background: #f0ad60; box-shadow: 0 0 6px rgba(240, 173, 96, 0.55); }

.atlas-note {
  position: absolute;
  z-index: 3;
  left: 14px;
  bottom: 12px;
  color: rgba(167, 194, 178, 0.58);
  font-size: 9px;
  line-height: 1.4;
  letter-spacing: 0.02em;
}

.atlas-inspector {
  display: flex;
  flex-direction: column;
  min-width: 0;
  padding: 16px 16px 11px;
  border-radius: 16px;
  background: linear-gradient(160deg, rgba(242, 237, 215, 0.105), rgba(235, 229, 199, 0.045));
  border: 1px solid rgba(205, 222, 201, 0.15);
  backdrop-filter: blur(3px);
}

.inspector-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
}

.inspector-eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: #f1bd78;
  font-family: "SFMono-Regular", Consolas, monospace;
  font-size: 9px;
  font-weight: 600;
  letter-spacing: 0.06em;
}

.inspector-top h3 {
  margin-top: 3px;
  color: #fff6df;
  font-family: var(--font-serif);
  font-size: 24px;
  font-weight: 700;
  line-height: 1.3;
  letter-spacing: -0.01em;
}

.inspector-live {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-top: 2px;
  padding: 3px 6px;
  border-radius: 5px;
  color: #94b7a6;
  background: rgba(139, 190, 165, 0.09);
  font-size: 9px;
  white-space: nowrap;
}

.inspector-live i { width: 5px; height: 5px; border-radius: 50%; background: #769f8a; }
.inspector-live.active { color: #ffd18b; background: rgba(223, 153, 78, 0.14); }
.inspector-live.active i { background: #ffc571; box-shadow: 0 0 0 3px rgba(250, 180, 95, 0.16); }

.inspector-whisper {
  margin-top: 7px;
  color: #b2cbbf;
  font-family: var(--font-serif);
  font-size: 12.5px;
  line-height: 1.75;
}

.inspector-numbers {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 5px;
  margin-top: 11px;
}

.inspector-numbers div {
  padding: 7px 3px 6px;
  border-radius: 8px;
  text-align: center;
  background: rgba(4, 25, 21, 0.28);
  border: 1px solid rgba(172, 203, 181, 0.09);
}

.inspector-numbers strong {
  display: block;
  color: #ffe0a6;
  font-family: var(--font-serif);
  font-size: 21px;
  line-height: 1.15;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.inspector-numbers span { display: block; margin-top: 2px; color: #99b5a6; font-size: 9px; white-space: nowrap; }

.inspector-composition {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 6px;
  margin-top: 8px;
  color: #b8d0c0;
  font-size: 9.5px;
}

.inspector-composition span {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 3px 6px;
  border-radius: 5px;
  background: rgba(159, 203, 178, 0.08);
}

.inspector-composition .rose { color: #ffcba4; background: rgba(216, 133, 93, 0.16); }

.threads-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px dashed rgba(199, 215, 190, 0.19);
  color: #d6e4d2;
  font-size: 10.5px;
  font-weight: 650;
  letter-spacing: 0.03em;
}

.threads-head small { color: #90af9d; font-size: 9.5px; font-weight: 500; }

.atlas-threads {
  display: flex;
  flex-direction: column;
  gap: 5px;
  margin-top: 6px;
}

.atlas-thread {
  display: block;
  padding: 7px 8px 6px;
  border-radius: 8px;
  background: rgba(4, 24, 20, 0.24);
  border: 1px solid rgba(169, 205, 185, 0.09);
  transition: background 0.2s, border-color 0.2s, transform 0.2s;
}

.atlas-thread:hover {
  background: rgba(236, 214, 168, 0.10);
  border-color: rgba(238, 195, 134, 0.28);
  transform: translateX(2px);
}

.thread-top { display: flex; align-items: center; justify-content: space-between; gap: 6px; }
.thread-no { color: #e6b876; font-family: Consolas, monospace; font-size: 8.5px; letter-spacing: 0.01em; }
.atlas-thread :deep(.status-badge) { font-size: 8.5px; padding: 0 4px; line-height: 1.55; }

.thread-bottom { display: flex; align-items: center; gap: 6px; margin-top: 3px; }
.thread-title { min-width: 0; flex: 1; color: #d7e4d8; font-size: 10.5px; line-height: 1.5; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.thread-signals { flex-shrink: 0; display: inline-flex; align-items: center; gap: 3px; }
.signal-chip { display: inline-flex; align-items: center; gap: 1px; padding: 1px 3px; border-radius: 4px; font-size: 8.5px; font-weight: 650; }
.signal-chip.echo { color: #ffd08a; background: rgba(213, 145, 73, 0.22); }
.signal-chip.rose { color: #ffbca1; background: rgba(206, 119, 95, 0.22); }
.thread-arrow { color: #e6b574; flex-shrink: 0; margin-left: 1px; }

.atlas-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 15px 8px;
  color: #99b5a6;
  font-size: 10.5px;
  line-height: 1.7;
}

.inspector-atlas-time { margin-top: auto; padding-top: 9px; color: rgba(163, 189, 170, 0.50); font-size: 8.5px; text-align: right; }

@media (max-width: 1120px) {
  .atlas-head { flex-direction: column; gap: 12px; }
  .atlas-totals { padding-top: 0; }
  .atlas-stage { grid-template-columns: 1fr; }
  .atlas-inspector { min-height: 0; }
  .atlas-map { min-height: 390px; }
}

@media (max-width: 760px) {
  .echo-atlas { padding: 18px 14px 15px; border-radius: 17px; }
  .atlas-heading h2 { font-size: 23px; }
  .atlas-totals { flex-wrap: wrap; }
  .atlas-totals div { flex: 1; min-width: 57px; padding: 7px 5px; }
  .atlas-totals strong { font-size: 21px; }
  .atlas-map { min-height: 310px; }
  .node-label { font-size: 8.5px; }
  .atlas-legend { display: none; }
  .atlas-note { bottom: 8px; }
  .inspector-numbers strong { font-size: 19px; }
}

@media (prefers-reduced-motion: reduce) {
  .echo-atlas, .node-ring, .node-halo { animation: none; }
  .atlas-node { transition: none; }
}
</style>
