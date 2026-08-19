<template>
  <section class="stats-card" :aria-labelledby="headingId">
    <div class="stats-card__head">
      <div>
        <p v-if="eyebrow" class="stats-eyebrow">{{ eyebrow }}</p>
        <h3 :id="headingId">{{ title }}</h3>
      </div>
      <p class="stats-card__total">
        {{ total.toLocaleString() }}<span>{{ unit }}</span>
      </p>
    </div>

    <div class="donut-layout">
      <svg class="donut-chart" viewBox="0 0 120 120" role="img" :aria-label="chartLabel">
        <circle class="donut-chart__track" cx="60" cy="60" r="46" />
        <circle
          v-for="segment in segments"
          :key="segment.key"
          class="donut-chart__segment"
          cx="60"
          cy="60"
          r="46"
          :stroke="segment.color"
          :stroke-dasharray="segment.dashArray"
          :stroke-dashoffset="segment.offset"
        />
        <text x="60" y="57" text-anchor="middle" class="donut-chart__value">
          {{ total.toLocaleString() }}
        </text>
        <text x="60" y="73" text-anchor="middle" class="donut-chart__label">{{ unit }}</text>
      </svg>

      <ul class="chart-list" :aria-label="`${title} 상세 수치`">
        <li v-for="segment in segments" :key="segment.key">
          <span class="chart-swatch" :style="{ backgroundColor: segment.color }"></span>
          <span class="chart-name">{{ segment.label }}</span>
          <strong>{{ segment.count.toLocaleString() }}{{ unit }}</strong>
          <em>{{ segment.ratio.toFixed(1) }}%</em>
        </li>
      </ul>
    </div>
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

const colors = ['#2f7d5c', '#1f9254', '#c77700', '#d6452c', '#6f5ea8', '#687386', '#118c8b'];
const circumference = 2 * Math.PI * 46;
const headingId = computed(() => `donut-${props.title.replaceAll(/\s+/g, '-')}`);
const total = computed(() => props.items.reduce((sum, item) => sum + Number(item.count || 0), 0));

const segments = computed(() => {
  let cumulative = 0;
  return props.items.map((item, index) => {
    const count = Number(item.count || 0);
    const ratio = total.value > 0 ? (count / total.value) * 100 : 0;
    const length = total.value > 0 ? (count / total.value) * circumference : 0;
    const segment = {
      key: item.key || `${item.label}-${index}`,
      label: item.label || item.key || '기타',
      count,
      ratio,
      color: colors[index % colors.length],
      dashArray: `${length} ${circumference - length}`,
      offset: -cumulative,
    };
    cumulative += length;
    return segment;
  });
});

const chartLabel = computed(() => {
  if (!segments.value.length) {
    return `${props.title}: 데이터 없음`;
  }
  return `${props.title}: ${segments.value
    .map((segment) => `${segment.label} ${segment.count}${props.unit}`)
    .join(', ')}`;
});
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

.stats-card__total {
  margin: 0;
  color: #2f7d5c;
  font-size: 24px;
  font-weight: 800;
  white-space: nowrap;
}

.stats-card__total span {
  margin-left: 2px;
  color: #999;
  font-size: 12px;
  font-weight: 500;
}

.donut-layout {
  display: grid;
  grid-template-columns: 160px minmax(0, 1fr);
  align-items: center;
  gap: 18px;
}

.donut-chart {
  width: 150px;
  height: 150px;
}

.donut-chart__track,
.donut-chart__segment {
  fill: none;
  stroke-width: 16;
}

.donut-chart__track {
  stroke: #eef1f5;
}

.donut-chart__segment {
  transform: rotate(-90deg);
  transform-origin: 60px 60px;
  stroke-linecap: round;
}

.donut-chart__value {
  fill: #1a1a1a;
  font-size: 18px;
  font-weight: 800;
}

.donut-chart__label {
  fill: #888;
  font-size: 11px;
}

.chart-list {
  display: flex;
  flex-direction: column;
  gap: 9px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.chart-list li {
  display: grid;
  grid-template-columns: 12px minmax(0, 1fr) auto auto;
  align-items: center;
  gap: 8px;
  color: #555;
  font-size: 13px;
}

.chart-swatch {
  width: 10px;
  height: 10px;
  border-radius: 50%;
}

.chart-name {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.chart-list strong {
  color: #222;
  font-weight: 800;
}

.chart-list em {
  color: #888;
  font-style: normal;
}

@media (max-width: 767px) {
  .donut-layout {
    grid-template-columns: 1fr;
  }

  .donut-chart {
    justify-self: center;
  }
}
</style>
