<script setup>
import { ArrowLeft, Compass } from 'lucide-vue-next'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
</script>

<template>
  <div class="not-found">
    <div class="nf-icon"><Compass :size="34" :stroke-width="1.5" /></div>
    <h1>这条路径没有通向任何工单</h1>
    <p>可能是链接写错了，或者这个页面已经搬走。</p>
    <router-link :to="auth.homePath" class="btn btn-primary"><ArrowLeft :size="17" />回到我的工作台</router-link>
  </div>
</template>

<style scoped>
.not-found {
  min-height: 72vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  padding: 40px 24px;
}
.nf-icon {
  width: 76px;
  height: 76px;
  display: grid;
  place-items: center;
  border-radius: 22px;
  background: var(--green-soft);
  border: 1px solid #d0e2d8;
  color: var(--green);
  margin-bottom: 20px;
}
h1 {
  font-family: var(--font-serif);
  font-size: 29px;
  font-weight: 700;
  line-height: 1.4;
}
p {
  margin-top: 8px;
  color: var(--muted);
  font-size: 13px;
}
.btn {
  margin-top: 23px;
}
</style>
