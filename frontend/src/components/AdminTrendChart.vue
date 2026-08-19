<template>
  <section class="stats-card stats-trend" aria-labelledby="admin-trend-title">
    <div class="stats-card__head">
      <div>
        <p class="stats-eyebrow">최근 14일</p>
        <h3 id="admin-trend-title">운영 활동 추세</h3>
      </div>
      <p class="stats-card__summary">{{ totalActivity.toLocaleString() }}건</p>
    </div>

    <svg class="trend-chart" viewBox="0 0 680 260" role="img" :aria-label="chartLabel">
      <g class="trend-grid" aria-hidden="true">
        <line v-for="line in gridLines" :key="line" x1="46" x2="660" :y1="line" :y2="line" />
      </g>
      <g v-for="series in plottedSeries" :key="series.key">
        <polyline class="trend-line" :points="series.points" :stroke="series.color" />
        <circle
          v-for="point in series.pointList"
          :key="`${series.key}-${point.x}`"
          class="trend-dot"
          :cx="point.x"
          :cy="point.y"
          r="3.5"
          :fill="series.color"
        />
      </g>
      <g class="trend-axis" aria-hidden="true">
        <line x1="46" x2="660" y1="226" y2="226" />
        <text x="46" y="246">{{ firstDateLabel }}</text>
        <text x="660" y="246" text-anchor="end">{{ lastDateLabel }}</text>
        <text x="42" y="28" text-anchor="end">{{ maxValue }}</text>
        <text x="42" y="230" text-anchor="end">0</text>
      </g>
    </svg>

    <ul class="trend-legend" aria-label="운영 활동 추세 범례">
      <li v-for="series in plottedSeries" :key="series.key">
        <span :style="{ backgroundColor: series.color }"></span>
        {{ series.label }}
        <strong>{{ series.total.toLocaleString() }}건</strong>
      </li>
    </ul>
  </section>
</template>

<script setup>
import { computed } from 'vue';

const props = defineProps({
  points: { type: Array, default: () => [] },
});

const seriesDefinitions = [
  { key: 'users', label: '신규 회원', color: '#2f7d5c' },
  { key: 'properties', label: '신규 매물', color: '#1f9254' },
  { key: 'reports', label: '신규 신고', color: '#d6452c' },
  { key: 'reviews', label: '후기', color: '#c77700' },
  { key: 'offers', label: '제안', color: '#6f5ea8' },
];

const chartWidth = 614;
const chartHeight = 198;
const startX = 46;
const bottomY = 226;
const gridLines = [28, 77.5, 127, 176.5, 226];

const maxValue = computed(() =>
  Math.max(
    1,
    ...props.points.flatMap((point) =>
      seriesDefinitions.map((series) => Number(point[series.key] || 0))
    )
  )
);

const plottedSeries = computed(() =>
  seriesDefinitions.map((series) => {
    const pointList = props.points.map((point, index) => {
      const step = props.points.length > 1 ? chartWidth / (props.points.length - 1) : 0;
      const value = Number(point[series.key] || 0);
      const x = startX + step * index;
      const y = bottomY - (value / maxValue.value) * chartHeight;
      return { x, y, value };
    });
    return {
      ...series,
      total: pointList.reduce((sum, point) => sum + point.value, 0),
      pointList,
      points: pointList.map((point) => `${point.x},${point.y}`).join(' '),
    };
  })
);

const totalActivity = computed(() =>
  plottedSeries.value.reduce((sum, series) => sum + series.total, 0)
);
const firstDateLabel = computed(() => formatDate(props.points[0]?.date));
const lastDateLabel = computed(() => formatDate(props.points.at(-1)?.date));
const chartLabel = computed(() =>
  plottedSeries.value
    .map((series) => `${series.label} ${series.total.toLocaleString()}건`)
    .join(', ')
);

function formatDate(date) {
  if (!date) {
    return '-';
  }
  return date.slice(5).replace('-', '.');
}
</script>

<style scoped>
.stats-card {
  border: 1px solid #eceef1;
  border-radius: 10px;
  background: #fff;
  padding: 20px;
}

.stats-trend {
  margin-top: 18px;
}

.stats-card__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 12px;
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
  font-size: 18px;
  font-weight: 800;
  white-space: nowrap;
}

.trend-chart {
  width: 100%;
  height: auto;
  display: block;
}

.trend-grid line {
  stroke: #eef1f5;
  stroke-width: 1;
}

.trend-axis line {
  stroke: #dfe4ec;
}

.trend-axis text {
  fill: #888;
  font-size: 12px;
}

.trend-line {
  fill: none;
  stroke-linecap: round;
  stroke-linejoin: round;
  stroke-width: 3;
}

.trend-dot {
  stroke: #fff;
  stroke-width: 2;
}

.trend-legend {
  display: flex;
  flex-wrap: wrap;
  gap: 10px 18px;
  margin: 12px 0 0;
  padding: 0;
  list-style: none;
}

.trend-legend li {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  color: #555;
  font-size: 13px;
}

.trend-legend span {
  width: 10px;
  height: 10px;
  border-radius: 50%;
}

.trend-legend strong {
  color: #222;
}
</style>
