<template>
  <section class="result-panel" aria-labelledby="news-price-result-title">
    <div v-if="errorMessage" class="alert-box" role="alert">{{ errorMessage }}</div>

    <div v-if="!result" class="empty-state">
      <p class="state-kicker">Result</p>
      <h2 id="news-price-result-title">분석 결과가 여기에 표시됩니다</h2>
      <p>
        뉴스를 먼저 수집하거나, 수집 후 분석을 실행하면 LangGraph가 기사 감성, 카테고리, 임베딩, ML
        앙상블을 거쳐 가격 방향 신호를 계산합니다.
      </p>
    </div>

    <template v-else>
      <div class="summary-card" :class="directionMeta.className">
        <div>
          <p class="state-kicker">Prediction</p>
          <h2 id="news-price-result-title">{{ directionMeta.label }}</h2>
          <p>{{ result.explanation }}</p>
        </div>
        <div class="score-block" aria-label="신호 점수">
          <strong>{{ formatSigned(result.signalScore, 1) }}</strong>
          <span>signal score</span>
        </div>
      </div>

      <div class="metric-grid">
        <div class="metric">
          <span>예상 영향률</span>
          <strong :class="impactClass">{{ formatSigned(result.expectedImpactPct, 2) }}%</strong>
        </div>
        <div class="metric">
          <span>신뢰도</span>
          <strong>{{ formatPercent(result.confidence) }}</strong>
        </div>
        <div class="metric">
          <span>분석 지역</span>
          <strong>{{ result.region }}</strong>
        </div>
      </div>

      <div class="probability-card">
        <h3>방향 확률</h3>
        <div v-for="item in probabilities" :key="item.key" class="probability-row">
          <span>{{ item.label }}</span>
          <div class="probability-track" aria-hidden="true">
            <i :class="item.key" :style="{ width: item.width }"></i>
          </div>
          <strong>{{ item.text }}</strong>
        </div>
      </div>

      <div class="signal-table-wrap">
        <div class="table-head">
          <h3>기사별 신호</h3>
          <span>{{ result.articleSignals?.length || 0 }}건</span>
        </div>
        <table class="signal-table">
          <thead>
            <tr>
              <th>기사</th>
              <th>감성</th>
              <th>분류</th>
              <th>영향</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="signal in result.articleSignals" :key="`${signal.title}-${signal.url}`">
              <td>
                <a v-if="signal.url" :href="signal.url" target="_blank" rel="noreferrer">
                  {{ signal.title }}
                </a>
                <span v-else>{{ signal.title }}</span>
                <small
                  >{{ signal.source || '출처 없음' }} ·
                  {{ signal.publishedAt || '날짜 없음' }}</small
                >
                <em>{{ signal.reason }}</em>
              </td>
              <td>{{ signal.sentiment }} {{ formatPercent(signal.sentimentConfidence) }}</td>
              <td>{{ signal.category }} {{ formatPercent(signal.categoryConfidence) }}</td>
              <td :class="Number(signal.impactScore) >= 0 ? 'positive' : 'negative'">
                {{ formatSigned(signal.impactScore, 1) }}
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="model-box">
        <h3>사용 모델</h3>
        <dl>
          <div v-for="item in modelItems" :key="item.label">
            <dt>{{ item.label }}</dt>
            <dd>{{ item.value }}</dd>
          </div>
        </dl>
      </div>

      <ul v-if="result.warnings?.length" class="warning-list" aria-label="분석 경고">
        <li v-for="warning in result.warnings" :key="warning">{{ warning }}</li>
      </ul>
    </template>
  </section>
</template>

<script setup>
import { computed } from 'vue';

const props = defineProps({
  result: { type: Object, default: null },
  errorMessage: { type: String, default: '' },
});

const directionMap = {
  UP: { label: '오를 가능성이 높습니다', className: 'is-up' },
  DOWN: { label: '내릴 가능성이 높습니다', className: 'is-down' },
  NEUTRAL: { label: '중립 신호가 우세합니다', className: 'is-neutral' },
};

const directionMeta = computed(() => directionMap[props.result?.direction] || directionMap.NEUTRAL);
const impactClass = computed(() =>
  Number(props.result?.expectedImpactPct) >= 0 ? 'positive' : 'negative'
);
const probabilities = computed(() => [
  buildProbability('up', '상승', props.result?.upProbability),
  buildProbability('neutral', '중립', props.result?.neutralProbability),
  buildProbability('down', '하락', props.result?.downProbability),
]);
const modelItems = computed(() => [
  { label: 'Workflow', value: props.result?.modelInfo?.workflow || '-' },
  { label: '감성', value: compactModel(props.result?.modelInfo?.sentimentModel) },
  { label: '임베딩', value: compactModel(props.result?.modelInfo?.embeddingModel) },
  { label: '예측', value: compactModel(props.result?.modelInfo?.directionModel) },
]);

function buildProbability(key, label, value) {
  const percent = Math.max(0, Math.min(100, Number(value || 0) * 100));
  return { key, label, width: `${percent}%`, text: `${percent.toFixed(1)}%` };
}

function formatPercent(value) {
  return `${(Number(value || 0) * 100).toFixed(1)}%`;
}

function formatSigned(value, digits) {
  const numberValue = Number(value || 0);
  return `${numberValue > 0 ? '+' : ''}${numberValue.toFixed(digits)}`;
}

function compactModel(value) {
  if (!value) {
    return '-';
  }
  const text = String(value);
  return text.length > 80 ? `${text.slice(0, 77)}...` : text;
}
</script>

<style src="./NewsPriceResultPanel.css" scoped></style>
