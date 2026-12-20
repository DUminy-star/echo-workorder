<script setup>
import { computed } from 'vue'
import { STATUS_META } from '../utils/format'

const props = defineProps({ status: { type: String, required: true } })
const meta = computed(() => STATUS_META[props.status] || { label: props.status || '未知状态', tone: 'closed' })
</script>

<template>
  <span class="status-badge" :class="`tone-${meta.tone}`">{{ meta.label }}</span>
</template>
