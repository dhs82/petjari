<template>
  <section class="page-hero board-hero" aria-labelledby="recommendations-title">
    <div class="page-hero-overlay"></div>
    <svg class="board-deco" viewBox="0 0 200 200" fill="none" aria-hidden="true">
      <circle cx="100" cy="100" r="60" stroke="rgba(255,255,255,0.16)" stroke-width="6" />
      <path
        d="M100 50l11 30 32 1-25 20 9 31-27-19-27 19 9-31-25-20 32-1z"
        stroke="rgba(255,255,255,0.22)"
        stroke-width="5"
        stroke-linejoin="round"
      />
    </svg>
    <div class="page-hero-inner">
      <p class="page-hero-label">RECOMMEND</p>
      <h1 id="recommendations-title" class="page-hero-title">맞춤 매물 추천</h1>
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
        <span>탐색</span>
        <span class="bc-sep">›</span>
        <span class="bc-current">맞춤 매물</span>
      </div>
    </div>
  </section>

  <main class="board">
    <section class="rec" aria-labelledby="rec-list-title">
      <div class="section-head section-head--left">
        <p class="section-head-light">반려동물 프로필과 최근 활동 기반</p>
        <div class="section-head-row">
          <h2 id="rec-list-title" class="section-head-bold">맞춤 매물 추천</h2>
          <button
            class="rec-refresh"
            :class="{ 'is-spinning': loading }"
            type="button"
            :disabled="loading"
            aria-label="추천 새로고침"
            title="추천 새로고침"
            @click="loadRecommendations"
          >
            <svg
              viewBox="0 0 24 24"
              width="18"
              height="18"
              fill="none"
              stroke="currentColor"
              stroke-width="1.8"
              stroke-linecap="round"
              stroke-linejoin="round"
              aria-hidden="true"
            >
              <path d="M21 12a9 9 0 1 1-2.64-6.36" />
              <path d="M21 4v5h-5" />
            </svg>
          </button>
        </div>
      </div>

      <div class="rec-cond" aria-label="추천에 사용된 사용자 신호">
        <div class="rec-cond-head">
          <h3 class="rec-cond-title">내 추천 기준</h3>
          <button
            class="btn-line btn-line--sm"
            type="button"
            :aria-expanded="editorOpen"
            @click="editorOpen = !editorOpen"
          >
            조건 수정
          </button>
        </div>

        <div class="rec-cond-chips">
          <span
            v-for="chip in profileChips"
            :key="chip.label"
            class="cond-chip"
            :class="{ acc: chip.strong }"
          >
            {{ chip.label }}
          </span>
        </div>

        <div v-show="editorOpen" class="rec-editor">
          <div class="rec-grid">
            <div class="rec-field" role="group" aria-label="거래 유형">
              <span class="pp-label">거래유형</span>
              <div class="pp-seg">
                <button
                  v-for="type in dealTypes"
                  :key="type"
                  type="button"
                  class="seg"
                  :class="{ 'is-on': dealType === type }"
                  :aria-pressed="dealType === type"
                  @click="dealType = type"
                >
                  {{ type }}
                </button>
              </div>
            </div>
            <div class="rec-field">
              <label class="pp-label" for="rec-sort">정렬</label>
              <select id="rec-sort" v-model="sortMode" class="form-select">
                <option>추천순</option>
                <option>펫자리 적합도순</option>
                <option>낮은가격순</option>
              </select>
            </div>
            <div class="rec-field">
              <label class="pp-label" for="rec-limit">추천 개수</label>
              <select
                id="rec-limit"
                v-model.number="resultLimit"
                class="form-select"
                @change="loadRecommendations"
              >
                <option :value="10">10개</option>
                <option :value="20">20개</option>
                <option :value="30">30개</option>
              </select>
            </div>
          </div>
          <div class="rec-editor-actions">
            <button class="btn-submit" type="button" @click="applyConditions">추천 받기</button>
          </div>
        </div>
      </div>

      <div class="rec-result-head">
        <p class="rec-count">
          추천 결과 <strong>{{ recommendations.length }}</strong
          >건
        </p>
        <select v-model="sortMode" class="list-sort" aria-label="추천 정렬">
          <option>추천순</option>
          <option>펫자리 적합도순</option>
          <option>낮은가격순</option>
        </select>
      </div>

      <div v-if="loading" class="rec-state" role="status">추천 매물을 계산하고 있습니다.</div>
      <div v-else-if="errorMessage" class="rec-state rec-state--error" role="alert">
        {{ errorMessage }}
      </div>
      <div v-else-if="recommendations.length === 0" class="rec-state">
        반려동물 동반 가능이 확인된 추천 매물이 없습니다. 정책이 확인된 매물을 다시 찾아보세요.
      </div>

      <div v-else class="rec-grid-cards">
        <article
          v-for="recommendation in recommendations"
          :key="recommendation.property.id"
          class="rec-card"
        >
          <RouterLink
            class="rec-card-link"
            :to="mapLink(recommendation)"
            :aria-label="`${recommendation.property.title} 지도에서 보기`"
          >
            <div
              class="rc-thumb"
              :class="{ 'rc-thumb--empty': !recommendation.property.thumbnailUrl }"
              :style="thumbnailStyle(recommendation.property)"
            >
              <span class="rc-deal">{{ tradeLabel(recommendation.property.tradeType) }}</span>
              <span class="rc-match">추천 {{ scoreLabel(recommendation) }}</span>
            </div>

            <div class="rc-body">
              <div class="rc-top">
                <strong>{{ priceOf(recommendation.property) }}</strong>
                <span>{{ propertySpec(recommendation.property) }}</span>
              </div>
              <h3>{{ recommendation.property.title }}</h3>
              <p>{{ shortAddress(recommendation.property) }}</p>
              <PetPolicyBadge :policy="policyOf(recommendation.property)" compact />
              <div class="rc-meta">
                <span>펫자리 적합도 {{ petFitLabel(recommendation) }}</span>
                <span>리뷰 {{ recommendation.property.reviewCount ?? 0 }}</span>
              </div>
            </div>
          </RouterLink>

          <div class="rc-reasons" aria-label="추천 이유">
            <span v-for="reason in recommendation.reasons" :key="reason">{{ reason }}</span>
          </div>

          <details class="rc-debug">
            <summary>추천 계산 보기</summary>
            <dl>
              <template v-for="row in debugRows(recommendation)" :key="row.label">
                <dt>{{ row.label }}</dt>
                <dd>{{ row.value }}</dd>
              </template>
            </dl>
          </details>
        </article>
      </div>
    </section>
  </main>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue';
import { apiFetch } from '../api.js';
import PetPolicyBadge from '../components/PetPolicyBadge.vue';
import { petAllowedValue, petPolicyStatus } from '../utils/pet-policy';
import { formatKrw } from '../utils/price';

const dealTypes = ['전체', '매매', '전세', '월세'];
const tradeCodes = {
  전체: '',
  매매: 'SALE',
  전세: 'JEONSE',
  월세: 'MONTHLY_RENT',
};
const tradeLabels = {
  SALE: '매매',
  JEONSE: '전세',
  MONTHLY_RENT: '월세',
};
const propertyTypeLabels = {
  APARTMENT: '아파트',
  OFFICETEL: '오피스텔',
  VILLA: '빌라',
  HOUSE: '주택',
  ROOM: '원룸',
  OTHER: '기타',
};

const editorOpen = ref(false);
const dealType = ref('전체');
const sortMode = ref('추천순');
const resultLimit = ref(20);
const loading = ref(false);
const errorMessage = ref('');
const recommendationResponse = ref({
  profile: null,
  recommendations: [],
});

const profileChips = computed(() => {
  const profile = recommendationResponse.value.profile ?? {};
  const signalCount = (profile.favoriteCount ?? 0) + (profile.recentCount ?? 0);

  return [
    { label: `관심매물 ${profile.favoriteCount ?? 0}개`, strong: Boolean(profile.favoriteCount) },
    { label: `최근 본 매물 ${profile.recentCount ?? 0}개`, strong: Boolean(profile.recentCount) },
    { label: `선호 지역 ${profile.topRegion || '기록 부족'}` },
    { label: `선호 거래 ${tradeLabel(profile.topTradeType)}` },
    { label: `선호 유형 ${typeLabel(profile.topPropertyType)}` },
    { label: `예산 ${formatKrw(profile.medianPrice, '기록 부족')}` },
    {
      label: signalCount > 0 ? '최근 행동 기반' : '반려생활 기본 기준',
      strong: true,
    },
  ];
});

const recommendations = computed(() => {
  // 거래유형 필터는 서버에서 top-N을 자르기 전에 적용된다(loadRecommendations).
  // 여기서는 정렬만 클라이언트에서 처리한다.
  const items = (recommendationResponse.value.recommendations ?? []).filter(
    (recommendation) => petAllowedValue(policyOf(recommendation.property)) === true
  );

  if (sortMode.value === '낮은가격순') {
    return items.sort((left, right) => priceValue(left.property) - priceValue(right.property));
  }

  if (sortMode.value === '펫자리 적합도순') {
    return items.sort(
      (left, right) => (right.debug?.petFitScore ?? -1) - (left.debug?.petFitScore ?? -1)
    );
  }

  return items.sort((left, right) => right.score - left.score);
});

onMounted(() => {
  loadRecommendations();
});

async function loadRecommendations() {
  loading.value = true;
  errorMessage.value = '';

  try {
    const params = new URLSearchParams({ limit: String(resultLimit.value) });
    const tradeCode = tradeCodes[dealType.value];
    if (tradeCode) {
      params.set('tradeType', tradeCode);
    }
    const response = await apiFetch(`/me/recommendations?${params.toString()}`);
    recommendationResponse.value = {
      profile: response.profile ?? null,
      recommendations: response.recommendations ?? [],
    };
  } catch (error) {
    errorMessage.value = error?.message || '추천 매물을 불러오지 못했습니다.';
  } finally {
    loading.value = false;
  }
}

function applyConditions() {
  editorOpen.value = false;
  loadRecommendations();
}

function mapLink(recommendation) {
  return {
    path: '/map',
    query: {
      propertyId: recommendation.property.id,
    },
  };
}

function thumbnailStyle(property) {
  if (!property.thumbnailUrl) {
    return {};
  }

  return {
    backgroundImage: `url('${property.thumbnailUrl}')`,
  };
}

function priceOf(property) {
  if (property.tradeType === 'MONTHLY_RENT') {
    return `${formatKrw(property.depositAmount, '가격 미정')} / ${formatKrw(
      property.monthlyRent,
      '가격 미정'
    )}`;
  }

  return formatKrw(
    property.tradeType === 'SALE' ? property.saleAmount : property.depositAmount,
    '가격 미정'
  );
}

function priceValue(property) {
  const value = property.tradeType === 'SALE' ? property.saleAmount : property.depositAmount;
  return Number.isFinite(Number(value)) ? Number(value) : Number.MAX_SAFE_INTEGER;
}

function propertySpec(property) {
  const parts = [typeLabel(property.propertyType)];

  if (property.areaM2) {
    parts.push(`${Number(property.areaM2).toFixed(1)}m2`);
  }

  return parts.filter(Boolean).join(' · ');
}

function shortAddress(property) {
  return [property.sido, property.sigungu, property.eupmyeondong].filter(Boolean).join(' ');
}

function tradeLabel(code) {
  return tradeLabels[code] ?? '기록 부족';
}

function typeLabel(code) {
  return propertyTypeLabels[code] ?? '기록 부족';
}

function policyOf(property) {
  return (
    property.petPolicy ??
    (Object.prototype.hasOwnProperty.call(property, 'petAllowed')
      ? { petAllowed: property.petAllowed }
      : null)
  );
}

function scoreLabel(recommendation) {
  const status = petPolicyStatus(policyOf(recommendation.property));
  return status.key === 'allowed'
    ? `${Math.round(Number(recommendation.score) || 0)}점`
    : status.label;
}

function petFitLabel(recommendation) {
  const status = petPolicyStatus(policyOf(recommendation.property));
  if (status.key !== 'allowed') {
    return status.label;
  }
  const score = recommendation.debug?.petFitScore;
  return Number.isFinite(Number(score)) ? `${Math.round(score)}점` : '미평가';
}

function debugRows(recommendation) {
  const debug = recommendation.debug ?? {};

  return [
    { label: '총점', value: point(recommendation.score) },
    { label: '관심매물 유사도', value: percent(debug.favoriteSimilarity) },
    { label: '최근 본 매물 유사도', value: percent(debug.recentSimilarity) },
    { label: '지역 유사도', value: percent(debug.regionSimilarity) },
    { label: '가격 유사도', value: percent(debug.priceSimilarity) },
    { label: '면적 유사도', value: percent(debug.areaSimilarity) },
    { label: '펫자리 적합도 가산점', value: point(debug.petFitPoints) },
    { label: '최신 매물 가산점', value: point(debug.recencyPoints) },
  ];
}

function percent(value) {
  return `${Math.round((Number(value) || 0) * 100)}%`;
}

function point(value) {
  return `${(Number(value) || 0).toFixed(1)}점`;
}
</script>

<style scoped>
.section-head-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.rec-refresh {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  padding: 0;
  border: 1px solid #d5dbe6;
  border-radius: 8px;
  background: #fff;
  color: #2f7d5c;
  cursor: pointer;
}

.rec-refresh:hover:not(:disabled),
.rec-refresh:focus-visible {
  border-color: #2f7d5c;
  background: #f2f7ff;
}

.rec-refresh:disabled {
  cursor: wait;
  opacity: 0.6;
}

.rec-refresh.is-spinning svg {
  animation: rec-refresh-spin 0.8s linear infinite;
}

@keyframes rec-refresh-spin {
  to {
    transform: rotate(360deg);
  }
}
</style>
