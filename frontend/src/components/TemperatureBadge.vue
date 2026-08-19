<script setup>
import { computed } from 'vue';

const props = defineProps({
  // 매너온도 (당근식, 36.5 시작)
  temperature: { type: [Number, String], default: 36.5 },
  size: { type: String, default: 'md' }, // 'sm' | 'md'
});

const value = computed(() => {
  const n = Number(props.temperature);
  return Number.isFinite(n) ? n : 36.5;
});

const label = computed(() => `${value.value.toFixed(1)}°C`);

// 당근 톤: 낮으면 차갑게(파랑), 36.5 기본은 초록, 높을수록 따뜻하게(주황·빨강).
const color = computed(() => {
  const t = value.value;
  if (t < 36.5) return '#4c8bf5';
  if (t < 42) return '#2f9e44';
  if (t < 50) return '#f59f00';
  return '#e8590c';
});
</script>

<template>
  <span
    class="temp-badge"
    :class="`temp-badge--${size}`"
    :style="{ color, borderColor: color }"
    :title="`매너온도 ${label}`"
    :aria-label="`매너온도 ${label}`"
  >
    <span aria-hidden="true">🌡️</span>{{ label }}
  </span>
</template>

<style scoped>
.temp-badge {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  border: 1px solid currentColor;
  border-radius: 999px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
  line-height: 1;
  white-space: nowrap;
}
.temp-badge--md {
  font-size: 12px;
  padding: 3px 8px;
}
.temp-badge--sm {
  font-size: 11px;
  padding: 2px 6px;
}
</style>
