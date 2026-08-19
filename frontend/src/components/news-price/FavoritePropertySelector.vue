<template>
  <section
    class="favorite-selector"
    :class="{ 'is-embedded': embedded }"
    aria-labelledby="favorite-selector-title"
  >
    <div v-if="!embedded" class="selector-head">
      <div>
        <p class="selector-kicker">Saved Properties</p>
        <h2 id="favorite-selector-title">관심 매물에서 선택</h2>
        <p>관심 매물을 선택하면 지역과 키워드를 채운 뒤 바로 뉴스 가격 분석을 실행합니다.</p>
      </div>
      <button
        type="button"
        class="reload-button"
        :class="{ 'is-loading': loading }"
        :disabled="loading || disabled"
        :aria-label="loading ? '관심 매물 새로고침 중' : '관심 매물 새로고침'"
        title="새로고침"
        @click="emit('reload')"
      >
        <svg
          class="reload-icon"
          viewBox="0 0 24 24"
          width="16"
          height="16"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          stroke-linecap="round"
          stroke-linejoin="round"
          aria-hidden="true"
        >
          <polyline points="23 4 23 10 17 10"></polyline>
          <polyline points="1 20 1 14 7 14"></polyline>
          <path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15"></path>
        </svg>
      </button>
    </div>
    <div v-else class="embedded-head">
      <p id="favorite-selector-title">
        관심 매물 <strong>{{ properties.length }}</strong
        >건
      </p>
      <button
        type="button"
        class="reload-button"
        :class="{ 'is-loading': loading }"
        :disabled="loading || disabled"
        :aria-label="loading ? '관심 매물 새로고침 중' : '관심 매물 새로고침'"
        title="새로고침"
        @click="emit('reload')"
      >
        <svg
          class="reload-icon"
          viewBox="0 0 24 24"
          width="16"
          height="16"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          stroke-linecap="round"
          stroke-linejoin="round"
          aria-hidden="true"
        >
          <polyline points="23 4 23 10 17 10"></polyline>
          <polyline points="1 20 1 14 7 14"></polyline>
          <path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15"></path>
        </svg>
      </button>
    </div>

    <p v-if="loading" class="selector-state" role="status">관심 매물을 불러오고 있습니다.</p>
    <p v-else-if="message" class="selector-state selector-state--warning" role="status">
      {{ message }}
    </p>
    <p v-else-if="properties.length === 0" class="selector-state">담긴 관심 매물이 없습니다.</p>

    <div v-else class="favorite-grid" role="list" aria-label="관심 매물">
      <button
        v-for="property in properties"
        :key="property.id"
        type="button"
        class="favorite-card"
        :class="{ 'is-selected': property.id === selectedId }"
        :disabled="disabled"
        :aria-pressed="property.id === selectedId"
        @click="emit('select', property)"
      >
        <span class="card-thumb" :style="thumbStyle(property)" aria-hidden="true">
          <span v-if="!property.thumbnailUrl">매물</span>
        </span>
        <span class="card-content">
          <span class="card-head">
            <span class="card-title">{{ property.title }}</span>
            <em>{{ tradeLabel(property.tradeType) }}</em>
          </span>
          <strong class="card-price">{{ priceLabel(property) }}</strong>
          <span class="card-meta">{{ regionLabel(property) }}</span>
          <span class="card-chips">
            <span>{{ propertyTypeLabel(property.propertyType) }}</span>
            <span v-if="property.areaM2">{{ Number(property.areaM2).toLocaleString() }}㎡</span>
            <span v-if="Number.isFinite(property.floor)">{{ property.floor }}층</span>
          </span>
        </span>
      </button>
    </div>
  </section>
</template>

<script setup>
import { formatKrw } from '../../utils/price';

defineProps({
  properties: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  message: { type: String, default: '' },
  selectedId: { type: Number, default: null },
  disabled: { type: Boolean, default: false },
  embedded: { type: Boolean, default: false },
});

const emit = defineEmits(['reload', 'select']);

const PROPERTY_TYPE_LABELS = {
  APARTMENT: '아파트',
  OFFICETEL: '오피스텔',
  VILLA: '빌라',
  HOUSE: '단독·주택',
  ROOM: '원룸',
  OTHER: '기타',
};

function tradeLabel(tradeType) {
  if (tradeType === 'JEONSE') {
    return '전세';
  }
  if (tradeType === 'MONTHLY_RENT') {
    return '월세';
  }
  return '매매';
}

function propertyTypeLabel(propertyType) {
  return PROPERTY_TYPE_LABELS[propertyType] || '매물';
}

function thumbStyle(property) {
  if (!property.thumbnailUrl) {
    return null;
  }
  return { backgroundImage: `url('${property.thumbnailUrl}')` };
}

function regionLabel(property) {
  return [property.sido, property.sigungu, property.eupmyeondong].filter(Boolean).join(' ');
}

function priceLabel(property) {
  if (property.tradeType === 'JEONSE') {
    return `전세 ${formatKrw(property.depositAmount, '가격 미정')}`;
  }
  if (property.tradeType === 'MONTHLY_RENT') {
    return `월세 ${formatKrw(property.depositAmount, '가격 미정')} / ${formatKrw(
      property.monthlyRent,
      '가격 미정'
    )}`;
  }
  return `매매 ${formatKrw(property.saleAmount, '가격 미정')}`;
}
</script>

<style scoped>
.favorite-selector {
  display: grid;
  gap: 14px;
  border: 1px solid #d8dee8;
  border-radius: 8px;
  background: #fff;
  padding: 16px;
}

.favorite-selector.is-embedded {
  border: 0;
  background: transparent;
  padding: 0;
}

.selector-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.selector-kicker {
  margin: 0 0 5px;
  color: #276a50;
  font-size: 0.76rem;
  font-weight: 900;
  text-transform: uppercase;
}

.selector-head h2 {
  margin: 0;
  color: #172033;
  font-size: 1.22rem;
}

.selector-head p {
  margin: 7px 0 0;
  color: #55606f;
  line-height: 1.5;
}

.embedded-head {
  display: flex;
  align-items: center;
  justify-content: flex-start;
  gap: 8px;
}

.embedded-head p {
  margin: 0;
  color: #55606f;
  font-weight: 700;
}

.embedded-head strong {
  color: #276a50;
}

.reload-button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border: 1px solid #b8c4d8;
  border-radius: 6px;
  background: #f8fafc;
  padding: 0;
  color: #276a50;
  cursor: pointer;
  transition:
    border-color 160ms ease,
    background-color 160ms ease,
    color 160ms ease;
}

.reload-button:hover:not(:disabled),
.reload-button:focus-visible {
  border-color: #8fb2e5;
  background: #eef5ff;
  color: #1d4f91;
}

.reload-icon {
  display: block;
}

.reload-button.is-loading .reload-icon {
  animation: reload-spin 0.8s linear infinite;
}

@keyframes reload-spin {
  to {
    transform: rotate(360deg);
  }
}

.selector-state {
  margin: 0;
  border-radius: 6px;
  background: #f6f8fb;
  padding: 11px 12px;
  color: #55606f;
}

.selector-state--warning {
  background: #fffaf0;
  color: #8a4b00;
}

.favorite-grid {
  display: grid;
  gap: 10px;
}

.favorite-card {
  display: grid;
  grid-template-columns: 74px minmax(0, 1fr);
  gap: 12px;
  align-items: stretch;
  min-width: 0;
  border: 1px solid #d8dee8;
  border-radius: 8px;
  background: #fff;
  padding: 10px;
  text-align: left;
  transition:
    border-color 160ms ease,
    background-color 160ms ease,
    box-shadow 160ms ease,
    transform 160ms ease;
}

.favorite-card:hover:not(:disabled),
.favorite-card:focus-visible {
  border-color: #8fb2e5;
  background: #f8fbff;
  box-shadow: 0 8px 18px rgba(22, 40, 72, 0.08);
  transform: translateY(-1px);
}

.favorite-card.is-selected {
  border-color: #276a50;
  background: #eef5ff;
  box-shadow: inset 3px 0 0 #276a50;
}

.card-thumb {
  display: grid;
  min-height: 74px;
  place-items: center;
  overflow: hidden;
  border-radius: 7px;
  background: linear-gradient(135deg, rgba(36, 87, 166, 0.16), rgba(27, 127, 77, 0.12)), #eef2f7;
  background-position: center;
  background-size: cover;
  color: #276a50;
  font-size: 0.78rem;
  font-weight: 900;
}

.card-content {
  display: grid;
  gap: 5px;
  min-width: 0;
}

.card-head {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 8px;
}

.card-head em {
  border-radius: 999px;
  background: #dbeafe;
  padding: 3px 8px;
  color: #1d4f91;
  font-size: 0.74rem;
  font-style: normal;
  font-weight: 900;
  line-height: 1.3;
  white-space: nowrap;
}

.card-title {
  min-width: 0;
  color: #172033;
  font-weight: 900;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.card-price {
  color: #172033;
  font-size: 0.95rem;
  font-weight: 800;
}

.card-meta {
  color: #667085;
  font-size: 0.86rem;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.card-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}

.card-chips span {
  border-radius: 999px;
  background: #f1f5f9;
  padding: 3px 8px;
  color: #475467;
  font-size: 0.75rem;
  font-weight: 800;
}

button:disabled {
  cursor: wait;
  opacity: 0.62;
}

@media (max-width: 640px) {
  .selector-head {
    display: grid;
  }

  .favorite-card {
    grid-template-columns: 62px minmax(0, 1fr);
  }
}
</style>
