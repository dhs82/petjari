<template>
  <aside class="npp-panel" aria-labelledby="news-price-form-title">
    <section class="condition-card" aria-labelledby="news-price-form-title">
      <div class="panel-head">
        <p class="panel-kicker">Analysis Input</p>
        <h2 id="news-price-form-title">분석 조건</h2>
        <p>분석에 사용할 조건을 직접 고르거나 관심 매물에서 가져올 수 있습니다.</p>
      </div>

      <div class="source-tabs" role="tablist" aria-label="분석 조건 선택 방식">
        <button
          id="source-tab-favorite"
          type="button"
          role="tab"
          class="source-tab"
          :class="{ 'is-active': sourceMode === 'favorite' }"
          :aria-selected="sourceMode === 'favorite'"
          aria-controls="source-panel-favorite"
          @click="emit('update:source-mode', 'favorite')"
        >
          <span>1</span>
          관심 매물
        </button>
        <button
          id="source-tab-quick"
          type="button"
          role="tab"
          class="source-tab"
          :class="{ 'is-active': sourceMode === 'quick' }"
          :aria-selected="sourceMode === 'quick'"
          aria-controls="source-panel-quick"
          @click="emit('update:source-mode', 'quick')"
        >
          <span>2</span>
          빠른 선택
        </button>
      </div>

      <div
        v-show="sourceMode === 'quick'"
        id="source-panel-quick"
        class="source-panel"
        role="tabpanel"
        aria-labelledby="source-tab-quick"
      >
        <div class="quick-list" aria-label="빠른 분석 조건">
          <button
            v-for="question in quickQuestions"
            :key="question.label"
            type="button"
            class="quick-button"
            :disabled="isBusy"
            @click="emit('apply-question', question)"
          >
            <span>{{ question.label }}</span>
            <small>{{ question.summary }}</small>
          </button>
        </div>
      </div>

      <div
        v-show="sourceMode === 'favorite'"
        id="source-panel-favorite"
        class="source-panel"
        role="tabpanel"
        aria-labelledby="source-tab-favorite"
      >
        <FavoritePropertySelector
          embedded
          :properties="favoriteProperties"
          :loading="favoriteLoading"
          :message="favoriteMessage"
          :selected-id="selectedFavoriteId"
          :disabled="isBusy"
          @reload="emit('reload-favorites')"
          @select="emit('select-favorite', $event)"
        />
      </div>
    </section>

    <form class="input-grid" @submit.prevent="emit('run-all')">
      <div class="field-row field-row--three">
        <label>
          시도
          <input
            :value="form.sido"
            class="form-input"
            type="text"
            autocomplete="address-level1"
            placeholder="서울"
            @input="updateField('sido', $event.target.value)"
          />
        </label>
        <label>
          시군구
          <input
            :value="form.sigungu"
            class="form-input"
            type="text"
            autocomplete="address-level2"
            placeholder="강남구"
            @input="updateField('sigungu', $event.target.value)"
          />
        </label>
        <label>
          읍면동
          <input
            :value="form.dong"
            class="form-input"
            type="text"
            placeholder="역삼동"
            @input="updateField('dong', $event.target.value)"
          />
        </label>
      </div>

      <label>
        뉴스 키워드
        <textarea
          :value="form.keywords"
          class="form-textarea"
          rows="3"
          placeholder="재건축, 교통, 공급, 상권"
          @input="updateField('keywords', $event.target.value)"
        ></textarea>
      </label>

      <div class="field-row field-row--three">
        <label>
          수집 기간
          <input
            :value="form.daysBack"
            class="form-input"
            type="number"
            min="1"
            max="3650"
            @input="updateField('daysBack', $event.target.value)"
          />
        </label>
        <label>
          기사 수
          <input
            :value="form.maxArticles"
            class="form-input"
            type="number"
            min="1"
            max="100"
            @input="updateField('maxArticles', $event.target.value)"
          />
        </label>
        <label>
          예측 기간
          <input
            :value="form.horizonDays"
            class="form-input"
            type="number"
            min="7"
            max="365"
            @input="updateField('horizonDays', $event.target.value)"
          />
        </label>
      </div>

      <label>
        분석 기준일
        <input
          :value="form.analysisDate"
          class="form-input"
          type="date"
          @input="updateField('analysisDate', $event.target.value)"
        />
      </label>

      <fieldset class="metric-box" :class="{ 'is-collapsed': !metricsOpen }">
        <legend class="metric-box__legend">
          <button
            type="button"
            class="metric-toggle"
            :aria-expanded="metricsOpen"
            aria-controls="market-metrics"
            @click="metricsOpen = !metricsOpen"
          >
            <span>시장 보조 지표</span>
            <svg
              class="metric-toggle__chevron"
              :class="{ 'is-open': metricsOpen }"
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
              <path d="M6 9l6 6 6-6" />
            </svg>
          </button>
        </legend>
        <div v-show="metricsOpen" id="market-metrics" class="field-row field-row--two">
          <label>
            30일 가격 모멘텀(%)
            <input
              :value="form.priceMomentum30d"
              class="form-input"
              type="number"
              step="0.1"
              @input="updateField('priceMomentum30d', $event.target.value)"
            />
          </label>
          <label>
            90일 가격 모멘텀(%)
            <input
              :value="form.priceMomentum90d"
              class="form-input"
              type="number"
              step="0.1"
              @input="updateField('priceMomentum90d', $event.target.value)"
            />
          </label>
          <label>
            거래량 변화율(%)
            <input
              :value="form.volumeChangePct"
              class="form-input"
              type="number"
              step="0.1"
              @input="updateField('volumeChangePct', $event.target.value)"
            />
          </label>
          <label>
            전세가율(%)
            <input
              :value="form.jeonseRatio"
              class="form-input"
              type="number"
              step="0.1"
              @input="updateField('jeonseRatio', $event.target.value)"
            />
          </label>
          <label>
            공급 지수
            <input
              :value="form.supplyIndex"
              class="form-input"
              type="number"
              step="0.1"
              @input="updateField('supplyIndex', $event.target.value)"
            />
          </label>
        </div>
      </fieldset>

      <div class="action-row">
        <button type="button" class="secondary-button" :disabled="isBusy" @click="emit('crawl')">
          {{ crawling ? '수집 중' : '뉴스 수집' }}
        </button>
        <button type="button" class="secondary-button" :disabled="isBusy" @click="emit('analyze')">
          {{ analyzing ? '분석 중' : '가격 방향 분석' }}
        </button>
        <button type="submit" class="primary-button" :disabled="isBusy">
          {{ isBusy ? '처리 중' : '수집 후 분석' }}
        </button>
      </div>

      <div
        v-if="progress.percent > 0 || progress.active"
        class="analysis-progress"
        :class="{ 'is-complete': progress.percent >= 100 && !progress.active }"
        :aria-busy="progress.active"
      >
        <div class="progress-meta">
          <span>{{ progress.label || '분석을 준비하고 있습니다.' }}</span>
          <strong>{{ progress.percent }}%</strong>
        </div>
        <div
          class="progress-track"
          role="progressbar"
          :aria-label="progress.label || '분석 진행률'"
          aria-valuemin="0"
          aria-valuemax="100"
          :aria-valuenow="progress.percent"
        >
          <i :style="{ width: `${progress.percent}%` }"></i>
        </div>
      </div>
    </form>
  </aside>
</template>

<script setup>
import { computed, ref } from 'vue';
import FavoritePropertySelector from './FavoritePropertySelector.vue';

// 시장 보조 지표는 선택 입력이라 기본 접힘. 토글로 펼친다.
const metricsOpen = ref(false);

const props = defineProps({
  form: { type: Object, required: true },
  quickQuestions: { type: Array, required: true },
  sourceMode: { type: String, default: 'quick' },
  favoriteProperties: { type: Array, default: () => [] },
  favoriteLoading: { type: Boolean, default: false },
  favoriteMessage: { type: String, default: '' },
  selectedFavoriteId: { type: Number, default: null },
  crawling: { type: Boolean, default: false },
  analyzing: { type: Boolean, default: false },
  progress: {
    type: Object,
    default: () => ({ active: false, percent: 0, label: '' }),
  },
});

const emit = defineEmits([
  'update:form',
  'update:source-mode',
  'crawl',
  'analyze',
  'run-all',
  'apply-question',
  'reload-favorites',
  'select-favorite',
]);
const isBusy = computed(() => props.crawling || props.analyzing);

function updateField(field, value) {
  emit('update:form', { ...props.form, [field]: value });
}
</script>

<style src="./NewsPriceControlPanel.css" scoped></style>
