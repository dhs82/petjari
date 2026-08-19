<template>
  <article class="adm-stat stats-metric" :class="toneClass">
    <p class="s-k">{{ label }}</p>
    <p class="s-v">
      {{ formattedValue }}
      <small v-if="unit">{{ unit }}</small>
    </p>
    <p v-if="caption" class="stats-metric__caption">{{ caption }}</p>
  </article>
</template>

<script setup>
import { computed } from 'vue';

const props = defineProps({
  label: { type: String, required: true },
  value: { type: [Number, String], required: true },
  unit: { type: String, default: '' },
  caption: { type: String, default: '' },
  tone: { type: String, default: 'default' },
});

const formattedValue = computed(() => {
  const numericValue = Number(props.value);
  if (Number.isFinite(numericValue)) {
    return Number.isInteger(numericValue)
      ? numericValue.toLocaleString()
      : numericValue.toLocaleString(undefined, { maximumFractionDigits: 1 });
  }
  return props.value;
});

const toneClass = computed(() => (props.tone === 'accent' ? 'is-accent' : `is-${props.tone}`));
</script>

<style scoped>
.stats-metric {
  min-height: 118px;
}

.stats-metric__caption {
  margin-top: 10px;
  color: #777;
  font-size: 12px;
  line-height: 1.45;
}

.stats-metric.is-warn .s-v {
  color: #c77700;
}

.stats-metric.is-danger .s-v {
  color: #d6452c;
}

.stats-metric.is-good .s-v {
  color: #1f9254;
}
</style>
