<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowRight,
  Eye,
  EyeOff,
  LockKeyhole,
  UserRound,
  ChevronRight,
  ArrowDown,
  ShieldCheck,
} from 'lucide-vue-next'
import EchoLogo from '../components/EchoLogo.vue'
import { useAuthStore } from '../stores/auth'
import { useToastStore } from '../stores/toast'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const toast = useToastStore()

const form = reactive({ username: '', password: '' })
const showPassword = ref(false)
const loading = ref(false)
const error = ref('')

const demoAccounts = [
  { username: 'dispatcher', password: '', roleLabel: '调度员', name: '林晓岚', description: '看全局、派单、追踪进度' },
  { username: 'student', password: '', roleLabel: '报修人', name: '周予安', description: '语音报修、查看进度、验收' },
  { username: 'student2', password: '', roleLabel: '共鸣人', name: '许知夏', description: '我也遇到了：带上原声共鸣' },
  { username: 'zhou', password: '', roleLabel: '维修技师', name: '周海峰', description: '接单、记录语音进展、完成维修' },
]

const waveBars = [9, 17, 25, 14, 31, 22, 39, 30, 19, 27, 43, 33, 21, 35, 47, 30, 22, 15, 27, 20, 13, 23, 17, 9]

function fillAccount(account) {
  form.username = account.username
  form.password = account.password
  error.value = ''
}

async function submit() {
  error.value = ''
  if (!form.username.trim()) {
    error.value = '请输入账号'
    return
  }
  if (!form.password) {
    error.value = '请输入密码'
    return
  }
  loading.value = true
  try {
    const user = await auth.login({ username: form.username.trim(), password: form.password })
    toast.success(`欢迎回来，${user.displayName}`)
    const redirect = typeof route.query.redirect === 'string' && route.query.redirect.startsWith('/')
      ? route.query.redirect
      : auth.homePath
    router.replace(redirect)
  } catch (e) {
    error.value = e.message || '登录失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <section class="story-panel">
      <div class="story-grain" aria-hidden="true"></div>
      <div class="story-brand">
        <EchoLogo :size="44" on-dark />
        <div>
          <strong>回声工单</strong>
          <span>校园维修协作</span>
        </div>
      </div>

      <div class="story-main">
        <p class="story-kicker">让每一个现场，都被认真听见</p>
        <h1>把现场的话，<br />变成<span>可执行的工单。</span></h1>
        <p class="story-lead">
          报修人说清现象，维修师傅记录现场，调度员把每一单送到合适的人手里。<br />语音直接进入流程，不必再对着空白表单逐项填写。
        </p>

        <div class="voice-example" aria-label="语音报修示例">
          <div class="example-top">
            <div class="example-wave" aria-hidden="true">
              <i v-for="(h, index) in waveBars" :key="index" :style="{ height: `${h}%` }"></i>
            </div>
            <div class="example-copy">
              <span>现场语音</span>
              <p>“图书馆三楼东侧洗手间的水管坏了，地面已经积水，有同学差点滑倒。”</p>
            </div>
          </div>
          <div class="example-down"><ArrowDown :size="15" /></div>
          <div class="ticket-result">
            <div class="result-mark"><ShieldCheck :size="19" /></div>
            <div class="result-copy">
              <strong>给排水故障 · 高优先级</strong>
              <span>图书馆三楼东侧洗手间 · 安全风险已提示</span>
            </div>
            <span class="result-status">待确认</span>
          </div>
        </div>
      </div>

      <div class="story-foot">
        <span>语音负责整理</span><i></i><span>系统负责流转</span><i></i><span>你负责最终确认</span>
      </div>
    </section>

    <section class="login-panel">
      <div class="login-inner">
        <header class="login-head">
          <p class="login-kicker">欢迎使用</p>
          <h2>登录回声工单</h2>
          <p>使用演示账号进入对应工作区，所有操作都连接真实的后端与数据库。</p>
        </header>

        <div v-if="route.query.expired" class="login-notice" role="status">
          登录状态已过期，请重新登录后继续。
        </div>

        <form class="login-form" novalidate @submit.prevent="submit">
          <label class="field">
            <span class="field-label">账号</span>
            <div class="input-icon-wrap">
              <UserRound :size="18" :stroke-width="1.8" />
              <input
                v-model="form.username"
                class="input has-icon"
                type="text"
                name="username"
                autocomplete="username"
                placeholder="请输入账号"
                maxlength="50"
              />
            </div>
          </label>
          <label class="field">
            <span class="field-label">密码</span>
            <div class="input-icon-wrap">
              <LockKeyhole :size="18" :stroke-width="1.8" />
              <input
                v-model="form.password"
                class="input has-icon has-suffix"
                :type="showPassword ? 'text' : 'password'"
                name="password"
                autocomplete="current-password"
                placeholder="请输入密码"
                maxlength="100"
              />
              <button
                type="button"
                class="password-toggle"
                :aria-label="showPassword ? '隐藏密码' : '显示密码'"
                @click="showPassword = !showPassword"
              >
                <EyeOff v-if="showPassword" :size="18" />
                <Eye v-else :size="18" />
              </button>
            </div>
          </label>

          <Transition name="error-fade">
            <p v-if="error" class="form-error" role="alert">
              <CircleAlertIcon />{{ error }}
            </p>
          </Transition>

          <button class="btn btn-primary btn-lg login-submit" type="submit" :disabled="loading">
            <span v-if="loading" class="submit-spinner"></span>
            {{ loading ? '正在验证…' : '进入工作台' }}
            <ArrowRight v-if="!loading" :size="18" />
          </button>
        </form>

        <div class="demo-block">
          <div class="demo-head">
            <span>演示账号</span>
            <small>点击填入演示账号；密码请在本地环境配置</small>
          </div>
          <div class="demo-list">
            <button
              v-for="account in demoAccounts"
              :key="account.username"
              type="button"
              class="demo-account"
              :class="{ selected: form.username === account.username }"
              @click="fillAccount(account)"
            >
              <span class="demo-role">{{ account.roleLabel }}</span>
              <span class="demo-person">
                <strong>{{ account.name }}</strong>
                <small>{{ account.description }}</small>
              </span>
              <span class="demo-username">{{ account.username }}</span>
              <ChevronRight :size="16" class="demo-chevron" />
            </button>
          </div>
        </div>

        <p class="login-foot">语音识别与分诊只生成建议，报修内容在提交前始终可改。</p>
      </div>
    </section>
  </div>
</template>

<script>
import { CircleAlert as CircleAlertIcon } from 'lucide-vue-next'
export default { components: { CircleAlertIcon } }
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: grid;
  grid-template-columns: minmax(0, 1.08fr) minmax(470px, 0.92fr);
  background: var(--surface);
}

.story-panel {
  position: relative;
  isolation: isolate;
  display: flex;
  flex-direction: column;
  padding: 42px clamp(40px, 5vw, 78px) 34px;
  min-height: 100vh;
  background: var(--green-deep);
  color: #f9f2e3;
  overflow: hidden;
}

.story-grain {
  position: absolute;
  z-index: -1;
  inset: 0;
  background-image:
    radial-gradient(circle at 102% -3%, transparent 0 185px, rgba(238, 184, 101, 0.11) 186px 187px, transparent 188px 241px, rgba(238, 184, 101, 0.075) 242px 243px, transparent 244px 305px, rgba(238, 184, 101, 0.05) 306px 307px, transparent 308px),
    radial-gradient(rgba(255, 247, 225, 0.075) 0.7px, transparent 0.75px);
  background-size: auto, 13px 13px;
}

.story-grain::after {
  content: "";
  position: absolute;
  width: 420px;
  height: 420px;
  left: -230px;
  bottom: -210px;
  border-radius: 50%;
  border: 1px solid rgba(240, 182, 94, 0.11);
  box-shadow: 0 0 0 58px rgba(240, 182, 94, 0.035), 0 0 0 122px rgba(240, 182, 94, 0.025);
}

.story-brand {
  display: flex;
  align-items: center;
  gap: 12px;
}

.story-brand > div {
  display: flex;
  flex-direction: column;
  line-height: 1.3;
}

.story-brand strong {
  font-family: var(--font-serif);
  font-size: 23px;
  letter-spacing: 0.05em;
  color: #fff9e9;
}

.story-brand span {
  margin-top: 3px;
  color: #b8c8be;
  font-size: 12px;
  letter-spacing: 0.15em;
}

.story-main {
  margin: auto 0;
  padding: 48px 0 42px;
  max-width: 630px;
}

.story-kicker {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  font-size: 13px;
  color: #e8b96f;
  letter-spacing: 0.13em;
  font-weight: 600;
}

.story-kicker::before {
  content: "";
  width: 25px;
  height: 1px;
  background: #e8b96f;
}

.story-main h1 {
  margin-top: 22px;
  font-family: var(--font-serif);
  font-weight: 700;
  font-size: clamp(42px, 4.9vw, 70px);
  line-height: 1.24;
  letter-spacing: -0.025em;
  color: #fff9ec;
  text-wrap: balance;
}

.story-main h1 span {
  color: #f2be70;
  white-space: nowrap;
}

.story-lead {
  margin-top: 24px;
  max-width: 520px;
  color: #c9d6cf;
  font-size: 15px;
  line-height: 1.95;
}

.voice-example {
  margin-top: 38px;
  max-width: 510px;
  padding: 17px 18px 15px;
  border-radius: 16px;
  background: rgba(8, 35, 29, 0.48);
  border: 1px solid rgba(235, 208, 163, 0.19);
  box-shadow: 0 18px 42px rgba(4, 21, 17, 0.22);
}

.example-top {
  display: flex;
  align-items: center;
  gap: 18px;
}

.example-wave {
  flex-shrink: 0;
  width: 116px;
  height: 51px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 3px;
  padding: 0 8px;
  border-radius: 10px;
  background: rgba(238, 179, 95, 0.1);
  border: 1px solid rgba(238, 179, 95, 0.17);
}

.example-wave i {
  width: 2px;
  min-height: 4px;
  border-radius: 4px;
  background: #f0b562;
  opacity: 0.92;
}

.example-copy {
  min-width: 0;
}

.example-copy span {
  color: #e8b96f;
  font-size: 11.5px;
  font-weight: 600;
  letter-spacing: 0.06em;
}

.example-copy p {
  margin-top: 4px;
  font-family: var(--font-serif);
  color: #f4eddd;
  font-size: 15.5px;
  line-height: 1.75;
  font-weight: 600;
}

.example-down {
  width: 28px;
  height: 28px;
  margin: 5px 0 3px 38px;
  display: grid;
  place-items: center;
  color: #daaa69;
  border-left: 1px dashed rgba(231, 184, 111, 0.4);
  transform: translateX(8px);
}

.ticket-result {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-top: 11px;
  border-top: 1px solid rgba(235, 222, 197, 0.12);
}

.result-mark {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  display: grid;
  place-items: center;
  flex-shrink: 0;
  background: #f0b562;
  color: #243a31;
}

.result-copy {
  display: flex;
  flex-direction: column;
  min-width: 0;
  flex: 1;
}

.result-copy strong {
  font-size: 13.5px;
  color: #fff4dd;
  letter-spacing: 0.01em;
}

.result-copy span {
  font-size: 11.5px;
  color: #a9c0b4;
  margin-top: 2px;
}

.result-status {
  flex-shrink: 0;
  font-size: 11px;
  color: #f0c887;
  padding: 3px 8px;
  border-radius: 5px;
  border: 1px solid rgba(240, 200, 135, 0.3);
  background: rgba(240, 200, 135, 0.08);
}

.story-foot {
  display: flex;
  align-items: center;
  gap: 10px;
  color: #9eb6a8;
  font-size: 11.5px;
  letter-spacing: 0.03em;
}

.story-foot i {
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: #e4ad60;
  opacity: 0.8;
}

.login-panel {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 42px clamp(32px, 5vw, 82px);
  background: #fffdf8;
  min-height: 100vh;
}

.login-inner {
  width: 100%;
  max-width: 430px;
}

.login-kicker {
  color: var(--amber-deep);
  font-size: 12.5px;
  font-weight: 650;
  letter-spacing: 0.1em;
  margin-bottom: 9px;
}

.login-head h2 {
  font-family: var(--font-serif);
  font-size: 35px;
  line-height: 1.3;
  letter-spacing: -0.02em;
  color: var(--ink);
}

.login-head > p:last-child {
  margin-top: 10px;
  color: var(--muted);
  font-size: 13.5px;
  line-height: 1.8;
}

.login-notice {
  margin-top: 18px;
  padding: 10px 12px;
  font-size: 13px;
  color: var(--amber-deep);
  background: var(--amber-soft);
  border: 1px solid #eed9ae;
  border-radius: 9px;
}

.login-form {
  display: flex;
  flex-direction: column;
  gap: 17px;
  margin-top: 26px;
}

.input-icon-wrap {
  position: relative;
}

.input-icon-wrap > svg {
  position: absolute;
  left: 13px;
  top: 50%;
  transform: translateY(-50%);
  color: #8d8b80;
  pointer-events: none;
  z-index: 1;
}

.input.has-icon {
  padding-left: 41px;
  height: 47px;
  border-radius: 11px;
  background: #fffefb;
}

.input.has-suffix {
  padding-right: 43px;
}

.password-toggle {
  position: absolute;
  right: 7px;
  top: 50%;
  transform: translateY(-50%);
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  color: var(--muted);
}

.password-toggle:hover {
  background: var(--green-wash);
  color: var(--green);
}

.login-submit {
  width: 100%;
  margin-top: 3px;
}

.submit-spinner {
  width: 16px;
  height: 16px;
  border-radius: 50%;
  border: 2px solid rgba(255, 250, 240, 0.32);
  border-top-color: #fffaf0;
  animation: spin 0.9s linear infinite;
}

.error-fade-enter-active, .error-fade-leave-active {
  transition: opacity 0.18s;
}
.error-fade-enter-from, .error-fade-leave-to {
  opacity: 0;
}

.demo-block {
  margin-top: 30px;
}

.demo-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
}

.demo-head span {
  font-weight: 650;
  font-size: 13px;
  color: var(--ink-soft);
}

.demo-head small {
  font-size: 11.5px;
  color: var(--muted-light);
}

.demo-list {
  display: flex;
  flex-direction: column;
  border-top: 1px solid var(--line);
}

.demo-account {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 11px 6px;
  width: 100%;
  text-align: left;
  border-bottom: 1px solid var(--line);
  transition: background-color 0.16s, padding-left 0.16s;
}

.demo-account:hover,
.demo-account.selected {
  background: #f8f3e8;
  padding-left: 10px;
  padding-right: 10px;
  border-radius: 7px;
}

.demo-role {
  width: 56px;
  flex-shrink: 0;
  font-size: 11.5px;
  font-weight: 650;
  color: var(--green);
}

.demo-person {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-width: 0;
  line-height: 1.5;
}

.demo-person strong {
  font-size: 13.5px;
  color: var(--ink);
  font-weight: 650;
}

.demo-person small {
  font-size: 11.5px;
  color: var(--muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.demo-username {
  font-family: "SFMono-Regular", Consolas, "Liberation Mono", monospace;
  font-size: 11.5px;
  color: #7e8179;
  flex-shrink: 0;
}

.demo-chevron {
  flex-shrink: 0;
  color: #b2aa9b;
}

.demo-account.selected .demo-chevron {
  color: var(--amber-deep);
}

.login-foot {
  margin-top: 25px;
  color: var(--muted-light);
  font-size: 11.5px;
  line-height: 1.7;
}

@media (max-width: 1100px) {
  .login-page {
    grid-template-columns: minmax(0, 1fr) minmax(440px, 0.95fr);
  }
  .story-main h1 {
    font-size: clamp(38px, 4.8vw, 56px);
  }
  .story-panel {
    padding-left: 40px;
    padding-right: 40px;
  }
  .example-wave {
    width: 86px;
  }
}

@media (max-width: 880px) {
  .login-page {
    display: block;
    background: var(--paper);
  }
  .story-panel {
    min-height: 0;
    padding: 26px 24px 30px;
  }
  .story-main {
    padding: 36px 0 10px;
  }
  .story-main h1 {
    font-size: clamp(36px, 8vw, 52px);
  }
  .story-lead {
    font-size: 14px;
  }
  .voice-example {
    margin-top: 24px;
  }
  .story-foot {
    display: none;
  }
  .login-panel {
    min-height: 0;
    align-items: flex-start;
    padding: 34px 24px 46px;
    background: transparent;
  }
  .login-inner {
    max-width: 560px;
    margin: 0 auto;
  }
}

@media (max-width: 520px) {
  .example-wave {
    display: none;
  }
  .demo-head {
    align-items: flex-start;
    flex-direction: column;
    gap: 2px;
  }
  .demo-username {
    display: none;
  }
  .story-foot {
    display: none;
  }
}
</style>
