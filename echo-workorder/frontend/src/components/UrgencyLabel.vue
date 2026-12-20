<script setup>
import { computed } from 'vue'
import { URGENCY_META } from '../utils/format'

const props = defineProps({ urgency: { type: String, required: true } })
const meta = computed(() => URGENCY_META[props.urgency] || { label: props.urgency || '普通', tone: 'normal' })
</script>

<template>
  <span class="urgency" :class="`tone-${meta.tone}`">{{ meta.label }}</span>
</template>
