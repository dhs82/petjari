<template>
  <section class="page-hero board-hero news-price-hero" aria-labelledby="news-price-title">
    <div class="page-hero-overlay"></div>
    <svg class="board-deco news-price-deco" viewBox="0 0 220 180" fill="none" aria-hidden="true">
      <path
        d="M34 130h152"
        stroke="rgba(255,255,255,0.18)"
        stroke-width="6"
        stroke-linecap="round"
      />
      <path
        d="M46 112l38-34 34 22 54-62"
        stroke="rgba(255,255,255,0.24)"
        stroke-width="7"
        stroke-linecap="round"
        stroke-linejoin="round"
      />
      <path
        d="M148 38h24v24"
        stroke="rgba(255,255,255,0.24)"
        stroke-width="7"
        stroke-linecap="round"
        stroke-linejoin="round"
      />
      <path
        d="M54 142V96M102 142v-42M150 142V72"
        stroke="rgba(255,255,255,0.14)"
        stroke-width="6"
        stroke-linecap="round"
      />
    </svg>
    <div class="page-hero-inner">
      <p class="page-hero-label">NEWS AI</p>
      <h1 id="news-price-title" class="page-hero-title">기사 분석</h1>
    </div>
    <div class="breadcrumb">
      <div class="breadcrumb-inner">
        <RouterLink to="/" class="bc-home" aria-label="홈">
          <svg
            viewBox="0 0 24 24"
            width="15"
            height="15"
            fill="none"
            stroke="currentColor"
            stroke-width="1.8"
          >
            <path d="M3 11l9-8 9 8"></path>
            <path d="M5 10v10h14V10"></path>
          </svg>
        </RouterLink>
        <span class="bc-sep">›</span>
        <span>분석</span>
        <span class="bc-sep">›</span>
        <span class="bc-current">기사 분석</span>
      </div>
    </div>
  </section>

  <main class="news-price-page">
    <section class="news-price-shell" aria-labelledby="news-price-summary-title">
      <header class="news-price-summary">
        <div>
          <p class="header-kicker">News ML Price Signal</p>
          <h2 id="news-price-summary-title">뉴스와 관심 매물 조건으로 가격 흐름을 확인하세요</h2>
          <p>
            지역 뉴스를 수집하고 감성, 이슈 분류, 임베딩, LightGBM + CatBoost 앙상블로
            상승·하락·중립 가능성을 계산합니다.
          </p>
        </div>
        <div class="header-status" aria-live="polite">
          <span>{{ statusMessage || '분석 조건을 입력하세요.' }}</span>
          <strong>{{ articles.length }}개 기사</strong>
        </div>
      </header>

      <div class="news-price-layout">
        <NewsPriceControlPanel
          :form="form"
          :quick-questions="quickNewsPriceQuestions"
          :source-mode="inputSourceMode"
          :favorite-properties="favoriteProperties"
          :favorite-loading="favoriteLoading"
          :favorite-message="favoriteMessage"
          :selected-favorite-id="selectedFavoriteId"
          :crawling="crawling"
          :analyzing="analyzing"
          :progress="progress"
          @update:form="updateForm"
          @update:source-mode="inputSourceMode = $event"
          @apply-question="handleQuickQuestion"
          @reload-favorites="loadFavoriteProperties"
          @select-favorite="selectFavoriteProperty"
          @crawl="crawlCurrentNews"
          @analyze="analyzeCurrentArticles"
          @run-all="runFullAnalysis"
        />

        <div class="news-price-output">
          <NewsPriceResultPanel :result="result" :error-message="errorMessage" />
          <NewsArticleReview
            :articles="articles"
            :crawl-response="crawlResponse"
            :warnings="crawlWarnings"
            :loading="crawling"
          />
        </div>
      </div>
    </section>
  </main>
</template>

<script setup>
import { onMounted, ref } from 'vue';
import { apiFetch } from '../api';
import NewsArticleReview from '../components/news-price/NewsArticleReview.vue';
import NewsPriceControlPanel from '../components/news-price/NewsPriceControlPanel.vue';
import NewsPriceResultPanel from '../components/news-price/NewsPriceResultPanel.vue';
import {
  quickNewsPriceQuestions,
  useNewsPricePrediction,
} from '../composables/useNewsPricePrediction';

const {
  form,
  articles,
  crawlResponse,
  result,
  crawlWarnings,
  errorMessage,
  crawling,
  analyzing,
  statusMessage,
  progress,
  updateForm,
  applyQuickQuestion,
  crawlCurrentNews,
  analyzeCurrentArticles,
  runFullAnalysis,
} = useNewsPricePrediction();

const favoriteProperties = ref([]);
const favoriteLoading = ref(false);
const favoriteMessage = ref('');
const selectedFavoriteId = ref(null);
const inputSourceMode = ref('favorite');

onMounted(loadFavoriteProperties);

async function loadFavoriteProperties() {
  favoriteLoading.value = true;
  favoriteMessage.value = '';
  try {
    favoriteProperties.value = await apiFetch('/favorites');
  } catch (error) {
    favoriteProperties.value = [];
    favoriteMessage.value =
      error.status === 401
        ? '로그인하면 관심 매물을 선택할 수 있습니다.'
        : error.message || '관심 매물을 불러오지 못했습니다.';
  } finally {
    favoriteLoading.value = false;
  }
}

function handleQuickQuestion(question) {
  selectedFavoriteId.value = null;
  applyQuickQuestion(question);
}

async function selectFavoriteProperty(property) {
  inputSourceMode.value = 'favorite';
  selectedFavoriteId.value = property.id;
  updateForm({
    ...form.value,
    ...favoritePropertyToForm(property),
  });
  statusMessage.value = `${property.title} 기준으로 분석을 시작합니다.`;
  await runFullAnalysis();
}

function favoritePropertyToForm(property) {
  return {
    sido: property.sido || '',
    sigungu: property.sigungu || '',
    dong: property.eupmyeondong || '',
    keywords: favoriteKeywords(property),
    priceMomentum30d: '',
    priceMomentum90d: '',
    volumeChangePct: '',
    jeonseRatio: '',
    supplyIndex: '',
  };
}

function favoriteKeywords(property) {
  return [
    property.title,
    property.sido,
    property.sigungu,
    property.eupmyeondong,
    propertyTypeLabel(property.propertyType),
    tradeTypeLabel(property.tradeType),
    '교통',
    '개발',
    '상권',
  ]
    .filter(Boolean)
    .join(', ');
}

function propertyTypeLabel(propertyType) {
  const labels = {
    APARTMENT: '아파트',
    OFFICETEL: '오피스텔',
    VILLA: '빌라',
    HOUSE: '단독주택',
    ROOM: '원룸',
    OTHER: '주거',
  };
  return labels[propertyType] || '';
}

function tradeTypeLabel(tradeType) {
  if (tradeType === 'JEONSE') {
    return '전세';
  }
  if (tradeType === 'MONTHLY_RENT') {
    return '월세';
  }
  return '매매';
}
</script>

<style scoped>
.news-price-hero {
  height: 280px;
}

.news-price-deco {
  width: 260px;
  height: 220px;
}

.news-price-page {
  background: #fff;
  padding: 46px 0 110px;
}

.news-price-shell {
  display: grid;
  gap: 20px;
  width: min(1240px, 100%);
  margin: 0 auto;
  padding: 0 48px;
}

.news-price-summary {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px;
  border: 1px solid #eceef1;
  border-radius: 10px;
  background: #fff;
  padding: 20px;
}

.header-kicker {
  margin: 0 0 6px;
  color: #276a50;
  font-size: 0.78rem;
  font-weight: 900;
  text-transform: uppercase;
}

.news-price-summary h2 {
  margin: 0;
  color: #1a1a1a;
  font-size: 18px;
  font-weight: 800;
}

.news-price-summary p {
  max-width: 760px;
  margin: 9px 0 0;
  color: #55606f;
  font-size: 14px;
  line-height: 1.6;
}

.header-status {
  display: grid;
  gap: 5px;
  min-width: 220px;
  border-left: 1px solid #e3e8f0;
  padding-left: 20px;
  color: #55606f;
  text-align: right;
}

.header-status strong {
  color: #172033;
  font-size: 1.15rem;
}

.news-price-layout {
  display: grid;
  grid-template-columns: minmax(330px, 430px) minmax(0, 1fr);
  gap: 18px;
  align-items: start;
}

.news-price-output {
  display: grid;
  gap: 16px;
  min-width: 0;
}

@media (max-width: 1040px) {
  .news-price-layout {
    grid-template-columns: 1fr;
  }

  .news-price-summary {
    display: grid;
  }

  .header-status {
    border-left: 0;
    border-top: 1px solid #e3e8f0;
    padding: 14px 0 0;
    text-align: left;
  }
}

@media (max-width: 640px) {
  .news-price-shell {
    padding: 0 20px;
  }

  .news-price-summary {
    padding: 18px;
  }
}
</style>
