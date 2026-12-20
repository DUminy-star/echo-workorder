<script setup>
defineProps({
  size: { type: Number, default: 38 },
  onDark: { type: Boolean, default: false },
})
</script>

<template>
  <svg :width="size" :height="size" viewBox="0 0 48 48" fill="none" aria-hidden="true">
    <rect width="48" height="48" rx="14" :fill="onDark ? '#efb35f' : '#173f35'" />
    <path
      d="M13 20v8M19.5 14v20M26 18v12M32.5 15v18M38 21v6"
      fill="none"
      :stroke="onDark ? '#173f35' : '#f2b65d'"
      stroke-width="3.2"
      stroke-linecap="round"
    />
  </svg>
</template>
