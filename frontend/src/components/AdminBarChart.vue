<template>
  <section class="stats-card" :aria-labelledby="headingId">
    <div class="stats-card__head">
      <div>
        <p v-if="eyebrow" class="stats-eyebrow">{{ eyebrow }}</p>
        <h3 :id="headingId">{{ title }}</h3>
      </div>
      <p v-if="summary" class="stats-card__summary">{{ summary }}</p>
    </div>

    <ul class="bar-list" :aria-label="`${title} 상세 수치`">
      <li v-for="item in normalizedItems" :key="item.key" class="bar-item">
        <div class="bar-item__top">
          <span>{{ item.label }}</span>
          <strong>{{ item.value.toLocaleString() }}{{ unit }}</strong>
        </div>
        <div class="bar-track" aria-hidden="true">
          <span
            class="bar-fill"
            :style="{ width: `${item.ratio}%`, backgroundColor: item.color }"
          ></span>
        </div>
        <p class="bar-item__meta">
          {{ item.ratio.toFixed(1) }}%
          <span v-if="item.total"> · 전체 {{ item.total.toLocaleString() }}{{ unit }}</span>
        </p>
      </li>
    </ul>
  </section>
</template>

<script setup>
import { computed } from 'vue';

const props = defineProps({
  title: { type: String, required: true },
  eyebrow: { type: String, default: '' },
  items: { type: Array, default: () => [] },
  unit: { type: String, default: '건' },
});

const colors = ['#2f7d5c', '#1f9254', '#c77700', '#d6452c', '#6f5ea8', '#118c8b', '#687386'];
const headingId = computed(() => `bars-${props.title.replaceAll(/\s+/g, '-')}`);
const summary = computed(() => {
  const total = normalizedItems.value.reduce((sum, item) => sum + item.value, 0);
  return total > 0 ? `${total.toLocaleString()}${props.unit}` : '데이터 없음';
});

const normalizedItems = computed(() =>
  props.items.map((item, index) => {
    const value = Number(item.count ?? item.available ?? 0);
    const total = Number(item.total || 0);
    return {
      key: item.key || `${item.label}-${index}`,
      label: item.label || item.key || '기타',
      value,
      total,
      ratio: Math.max(0, Math.min(100, Number(item.ratio || 0))),
      color: colors[index % colors.length],
    };
  })
);
</script>

<style scoped>
.stats-card {
  border: 1px solid #eceef1;
  border-radius: 10px;
  background: #fff;
  padding: 20px;
}

.stats-card__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 18px;
}

.stats-card__head h3 {
  margin: 0;
  color: #1a1a1a;
  font-size: 16px;
  font-weight: 800;
}

.stats-eyebrow {
  margin: 0 0 4px;
  color: #888;
  font-size: 12px;
  font-weight: 700;
}

.stats-card__summary {
  margin: 0;
  color: #2f7d5c;
  font-size: 14px;
  font-weight: 800;
  white-space: nowrap;
}

.bar-list {
  display: flex;
  flex-direction: column;
  gap: 15px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.bar-item__top {
  display: flex;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 7px;
  color: #555;
  font-size: 13px;
}

.bar-item__top strong {
  color: #222;
  font-weight: 800;
  white-space: nowrap;
}

.bar-track {
  height: 10px;
  overflow: hidden;
  border-radius: 6px;
  background: #eef1f5;
}

.bar-fill {
  display: block;
  height: 100%;
  min-width: 2px;
  border-radius: inherit;
}

.bar-item__meta {
  margin: 6px 0 0;
  color: #888;
  font-size: 12px;
}
</style>
