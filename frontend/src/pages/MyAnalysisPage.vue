<template>
  <section class="page-hero board-hero" aria-labelledby="my-analysis-title">
    <div class="page-hero-overlay"></div>
    <svg class="board-deco" viewBox="0 0 200 200" fill="none" aria-hidden="true">
      <path
        d="M42 142h116"
        stroke="rgba(255,255,255,0.18)"
        stroke-width="6"
        stroke-linecap="round"
      />
      <path
        d="M58 126l28-34 28 16 34-52"
        stroke="rgba(255,255,255,0.24)"
        stroke-width="6"
        stroke-linecap="round"
        stroke-linejoin="round"
      />
      <path
        d="M70 148V92M102 148v-38M134 148V70"
        stroke="rgba(255,255,255,0.16)"
        stroke-width="6"
        stroke-linecap="round"
      />
      <path
        d="M58 54h28M72 40v28"
        stroke="rgba(255,255,255,0.18)"
        stroke-width="6"
        stroke-linecap="round"
      />
    </svg>
    <div class="page-hero-inner">
      <p class="page-hero-label">PET-FIT MATCH</p>
      <h1 id="my-analysis-title" class="page-hero-title">우리 아이 맞춤 분석</h1>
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
        <span>{{ breadcrumbParent }}</span>
        <span class="bc-sep">›</span>
        <span class="bc-current">우리 아이 맞춤 분석</span>
      </div>
    </div>
  </section>

  <main class="board">
    <section class="my-analysis" aria-labelledby="my-analysis-heading">
      <div class="section-head section-head--left">
        <p class="section-head-light">{{ member.name || auth.user?.name || '회원' }}님의</p>
        <h2 id="my-analysis-heading" class="section-head-bold">반려생활 추천 기준</h2>
      </div>

      <p v-if="loadError" class="my-analysis-alert" role="alert">{{ loadError }}</p>

      <section class="my-signal-grid" aria-label="나의 활동 요약">
        <article class="my-signal-card is-primary">
          <span>추천 신뢰도</span>
          <strong>{{ confidenceLabel }}</strong>
          <small>{{ totalSignalCount }}개 활동 신호</small>
        </article>
        <article
          class="my-signal-card my-signal-card--toggle"
          :class="{ 'is-signal-off': !favoriteSignalEnabled }"
        >
          <button
            type="button"
            class="my-signal-toggle"
            :class="{ 'is-on': favoriteSignalEnabled }"
            :aria-pressed="String(favoriteSignalEnabled)"
            aria-label="관심 매물 추천 적용 여부"
            @click="favoriteSignalEnabled = !favoriteSignalEnabled"
          >
            <span aria-hidden="true"></span>
            <em>{{ favoriteSignalEnabled ? 'ON' : 'OFF' }}</em>
          </button>
          <span>관심 매물</span>
          <strong>{{ favorites.length }}건</strong>
          <small>{{ favoriteSignalEnabled ? '추천 적용 중' : '추천 제외 중' }}</small>
        </article>
        <article
          class="my-signal-card my-signal-card--toggle"
          :class="{ 'is-signal-off': !recentSignalEnabled }"
        >
          <button
            type="button"
            class="my-signal-toggle"
            :class="{ 'is-on': recentSignalEnabled }"
            :aria-pressed="String(recentSignalEnabled)"
            aria-label="최근 본 매물 추천 적용 여부"
            @click="recentSignalEnabled = !recentSignalEnabled"
          >
            <span aria-hidden="true"></span>
            <em>{{ recentSignalEnabled ? 'ON' : 'OFF' }}</em>
          </button>
          <span>최근 본 매물</span>
          <strong>{{ recentProperties.length }}건</strong>
          <small>{{ recentSignalEnabled ? '추천 적용 중' : '추천 제외 중' }}</small>
        </article>
        <article class="my-signal-card">
          <span>반려동물 프로필</span>
          <strong>{{ petProfileLabel }}</strong>
          <small>프로필과 활동을 함께 반영</small>
        </article>
      </section>

      <section class="my-analysis-layout">
        <aside class="my-score-card" aria-labelledby="my-score-title">
          <div class="my-card-head">
            <h3 id="my-score-title" class="pp-card-title">우리 아이 기준 그래프</h3>
            <div class="my-mode-toggle" role="group" aria-label="가중치 설정 방식">
              <button
                type="button"
                :class="{ 'is-on': scoreMode === 'auto' }"
                :aria-pressed="String(scoreMode === 'auto')"
                @click="scoreMode = 'auto'"
              >
                자동
              </button>
              <button
                type="button"
                :class="{ 'is-on': scoreMode === 'manual' }"
                :aria-pressed="String(scoreMode === 'manual')"
                @click="scoreMode = 'manual'"
              >
                수동
              </button>
            </div>
          </div>

          <!-- 자동: 추천 가중치 그래프 -->
          <div
            v-if="scoreMode === 'auto'"
            class="my-score-chart"
            role="table"
            aria-label="펫자리 적합도 추천 가중치 그래프"
          >
            <div v-for="row in weightRows" :key="row.key" class="my-score-row" role="row">
              <span role="cell">{{ row.label }}</span>
              <span role="cell" class="my-score-meter">
                <i :style="{ width: `${meterPct(row.recommended)}%` }"></i>
              </span>
              <em role="cell" class="my-score-val">{{ row.recommended }}</em>
            </div>
          </div>

          <!-- 수동: 사용자가 직접 가중치 조정 -->
          <div v-else class="my-score-edit" aria-label="가중치 직접 조정">
            <div v-for="cat in weightRows" :key="cat.key" class="my-edit-row">
              <span class="my-edit-label">{{ cat.label }}</span>
              <span class="my-edit-track">
                <span class="my-edit-fill" :style="{ width: fillWidth(weights[cat.key]) }"></span>
                <input
                  v-model.number="weights[cat.key]"
                  type="range"
                  min="0"
                  max="50"
                  step="5"
                  class="my-edit-range"
                  :aria-label="`${cat.label} 가중치`"
                />
              </span>
              <em class="my-edit-val">{{ weights[cat.key] }}</em>
            </div>
          </div>

          <div class="my-score-actions">
            <p
              v-if="weightMessage"
              class="reg-access-note my-save-message"
              :class="{ 'is-ok': weightOk }"
              role="status"
            >
              {{ weightMessage }}
            </p>
            <button
              type="button"
              class="btn-submit"
              :disabled="savingWeights || (scoreMode === 'auto' && weightsMatchRecommendation)"
              @click="saveWeights"
            >
              {{ saveButtonText }}
            </button>
          </div>
        </aside>
      </section>

      <section class="my-activity-grid" aria-label="나의 매물 활동">
        <article class="my-list-card" :class="{ 'is-signal-off': !recentSignalEnabled }">
          <div class="my-card-head">
            <h3 class="pp-card-title">최근 본 매물</h3>
            <RouterLink to="/map" class="my-more">지도에서 보기 ›</RouterLink>
          </div>
          <p v-if="loading" class="my-empty" role="status">최근 본 매물을 불러오고 있습니다.</p>
          <div v-else-if="recentProperties.length" class="my-property-list">
            <RouterLink
              v-for="property in recentProperties.slice(0, 3)"
              :key="property.id"
              class="my-property-row"
              :to="mapLink(property)"
            >
              <span
                class="my-row-thumb"
                :style="thumbnailStyle(property)"
                aria-hidden="true"
              ></span>
              <span>
                <strong>{{ property.title }}</strong>
                <small>{{ propertySummary(property) }}</small>
              </span>
              <em>{{ tradeWord(property.tradeType) }}</em>
            </RouterLink>
          </div>
          <p v-else class="my-empty">
            최근 본 매물이 없습니다. 지도에서 매물을 열어보면 기록됩니다.
          </p>
        </article>

        <article class="my-list-card" :class="{ 'is-signal-off': !favoriteSignalEnabled }">
          <div class="my-card-head">
            <h3 class="pp-card-title">관심 매물</h3>
            <RouterLink to="/favorites" class="my-more">전체 보기 ›</RouterLink>
          </div>
          <p v-if="loading" class="my-empty" role="status">관심 매물을 불러오고 있습니다.</p>
          <div v-else-if="favorites.length" class="my-property-list">
            <RouterLink
              v-for="property in favorites.slice(0, 3)"
              :key="property.id"
              class="my-property-row"
              to="/favorites"
            >
              <span
                class="my-row-thumb"
                :style="thumbnailStyle(property)"
                aria-hidden="true"
              ></span>
              <span>
                <strong>{{ property.title }}</strong>
                <small>{{ propertySummary(property) }}</small>
              </span>
              <em>{{ tradeWord(property.tradeType) }}</em>
            </RouterLink>
          </div>
          <p v-else class="my-empty">
            관심 매물이 없습니다. 마음에 드는 매물을 담으면 추천 기준이 더 선명해집니다.
          </p>
        </article>
      </section>
    </section>
  </main>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { useRoute } from 'vue-router';
import { apiFetch } from '../api';
import { auth } from '../stores/auth';
import {
  CATEGORY_META,
  DEFAULT_WEIGHTS,
  toDisplayWeights,
  toServerWeights,
} from '../utils/pet-fit-score';

const route = useRoute();
const member = reactive({ email: '', name: '', phone: '', role: 'USER', status: 'ACTIVE' });
const petProfile = reactive({
  primaryPetType: null,
  petSize: null,
  petCount: 0,
  hasMobilityNeeds: false,
  needsQuietHome: false,
  needsNearbyVet: false,
  needsWalkingSpace: false,
});
const weights = reactive({ ...DEFAULT_WEIGHTS });
const favorites = ref([]);
const recentProperties = ref([]);
const favoriteSignalEnabled = ref(true);
const recentSignalEnabled = ref(true);
const loading = ref(false);
const loadError = ref('');
const savingWeights = ref(false);
const weightMessage = ref('');
const weightOk = ref(false);
// 가중치 설정 방식: 'auto'=추천값 사용 / 'manual'=사용자가 직접 슬라이더로 조정
const scoreMode = ref('auto');

const breadcrumbParent = computed(() => route.meta.breadcrumbParent || '분석');
const activeFavorites = computed(() => (favoriteSignalEnabled.value ? favorites.value : []));
const activeRecentProperties = computed(() =>
  recentSignalEnabled.value ? recentProperties.value : []
);
const profile = computed(() =>
  buildActivityProfile(activeFavorites.value, activeRecentProperties.value)
);
const totalSignalCount = computed(
  () =>
    Number(profile.value.favoriteCount || 0) +
    Number(profile.value.recentCount || 0) +
    (petProfile.primaryPetType ? 1 : 0)
);
const petProfileLabel = computed(() => {
  const type = {
    DOG: '강아지',
    CAT: '고양이',
    BOTH: '강아지·고양이',
    OTHER: '그 외 반려동물',
  }[petProfile.primaryPetType];
  return type ? `${type} ${petProfile.petCount || 1}마리` : '등록 전';
});

const recommendedWeights = computed(() => buildRecommendedWeights());
const weightRows = computed(() =>
  CATEGORY_META.map((category) => ({
    ...category,
    recommended: recommendedWeights.value[category.key] ?? 0,
  }))
);
const confidenceLabel = computed(() => {
  if (totalSignalCount.value >= 8) {
    return '높음';
  }
  if (totalSignalCount.value >= 3) {
    return '보통';
  }
  if (totalSignalCount.value > 0) {
    return '초기';
  }
  return '기본';
});
const weightsMatchRecommendation = computed(() =>
  CATEGORY_META.every(
    (category) => Number(weights[category.key] || 0) === recommendedWeights.value[category.key]
  )
);
const saveButtonText = computed(() => (savingWeights.value ? '저장 중...' : '저장하기'));

const TRADE_LABELS = { SALE: '매매', JEONSE: '전세', MONTHLY_RENT: '월세' };
const TYPE_LABELS = {
  APARTMENT: '아파트',
  OFFICETEL: '오피스텔',
  VILLA: '빌라',
  HOUSE: '단독·주택',
  ROOM: '원룸',
  OTHER: '기타',
};

onMounted(loadDashboard);

async function loadDashboard() {
  loading.value = true;
  loadError.value = '';
  const results = await Promise.allSettled([
    loadMember(),
    loadPetProfile(),
    loadWeights(),
    loadFavorites(),
    loadRecentProperties(),
  ]);
  if (results.every((result) => result.status === 'rejected')) {
    loadError.value = '나의 분석 데이터를 불러오지 못했습니다.';
  }
  loading.value = false;
}

async function loadMember() {
  const payload = await apiFetch('/member');
  Object.assign(member, payload);
}

async function loadWeights() {
  try {
    const payload = await apiFetch('/me/pet-fit-weights');
    Object.assign(weights, { ...DEFAULT_WEIGHTS, ...toDisplayWeights(payload) });
  } catch {
    Object.assign(weights, { ...DEFAULT_WEIGHTS });
  }
}

async function loadPetProfile() {
  const payload = await apiFetch('/me/pet-profile');
  Object.assign(petProfile, payload);
}

async function loadFavorites() {
  try {
    favorites.value = await apiFetch('/favorites');
  } catch {
    favorites.value = [];
  }
}

async function loadRecentProperties() {
  try {
    recentProperties.value = await apiFetch('/me/recent-properties?limit=8');
  } catch {
    recentProperties.value = [];
  }
}

async function saveWeights() {
  savingWeights.value = true;
  weightMessage.value = '';
  // 자동이면 추천값을, 수동이면 사용자가 조정한 현재값을 저장한다.
  const target = scoreMode.value === 'manual' ? { ...weights } : { ...recommendedWeights.value };
  try {
    const payload = await apiFetch('/me/pet-fit-weights', {
      method: 'PUT',
      body: JSON.stringify(toServerWeights(target)),
    });
    Object.assign(weights, target);
    if (payload.weights) {
      Object.assign(weights, toDisplayWeights(payload.weights));
    }
    weightOk.value = true;
    weightMessage.value = '펫자리 적합도 기준을 저장했습니다.';
  } catch (error) {
    weightOk.value = false;
    weightMessage.value = error.message || '저장에 실패했습니다.';
  } finally {
    savingWeights.value = false;
  }
}

function buildActivityProfile(favoriteSignals, recentSignals) {
  const weightedSignals = [
    ...favoriteSignals.map((property) => ({ property, weight: 2 })),
    ...recentSignals.map((property) => ({ property, weight: 1 })),
  ];
  const allSignals = [...favoriteSignals, ...recentSignals];

  return {
    favoriteCount: favoriteSignals.length,
    recentCount: recentSignals.length,
    topRegion: topWeightedValue(weightedSignals, (property) =>
      [property.sido, property.sigungu].filter(Boolean).join(' ')
    ),
    topTradeType: topWeightedValue(weightedSignals, (property) => property.tradeType),
    topPropertyType: topWeightedValue(weightedSignals, (property) => property.propertyType),
    medianAreaM2: medianNumber(allSignals.map((property) => property.areaM2)),
  };
}

function topWeightedValue(weightedSignals, pick) {
  const scores = new Map();
  weightedSignals.forEach(({ property, weight }) => {
    const value = pick(property);
    if (!value) {
      return;
    }
    scores.set(value, (scores.get(value) || 0) + weight);
  });
  return [...scores.entries()].sort((left, right) => right[1] - left[1])[0]?.[0] || '';
}

function medianNumber(values) {
  const sorted = values
    .map(Number)
    .filter(Number.isFinite)
    .sort((left, right) => left - right);
  if (!sorted.length) {
    return undefined;
  }
  return sorted[Math.floor(sorted.length / 2)];
}

function buildRecommendedWeights() {
  const next = { ...DEFAULT_WEIGHTS };
  const signalCount = totalSignalCount.value;
  const type = profile.value.topPropertyType;
  const medianArea = Number(profile.value.medianAreaM2);

  if (signalCount > 0) {
    next.petMobilitySafety += 5;
  }
  if (type === 'APARTMENT' || type === 'OFFICETEL') {
    next.access += 10;
    next.transit += 3;
  }
  if (type === 'VILLA' || type === 'HOUSE' || type === 'ROOM') {
    next.walkingParks += 8;
  }
  if (Number.isFinite(medianArea) && medianArea <= 45) {
    next.petMobilitySafety += 4;
    next.dailyConvenience += 3;
  }
  if (profile.value.topRegion) {
    next.veterinary += 4;
    next.petServices += 4;
    next.dailyConvenience += 4;
  }
  if (petProfile.hasMobilityNeeds) {
    next.access += 8;
    next.petMobilitySafety += 12;
  }
  if (petProfile.needsQuietHome) {
    next.petMobilitySafety += 12;
  }
  if (petProfile.needsNearbyVet) {
    next.veterinary += 15;
  }
  if (petProfile.needsWalkingSpace) {
    next.walkingParks += 15;
  }
  if (petProfile.primaryPetType === 'DOG' || petProfile.primaryPetType === 'BOTH') {
    next.walkingParks += 5;
  }
  if (petProfile.primaryPetType === 'CAT' || petProfile.primaryPetType === 'BOTH') {
    next.petMobilitySafety += 5;
  }
  if (petProfile.petSize === 'LARGE' || petProfile.petSize === 'MIXED') {
    next.walkingParks += 8;
    next.access += 5;
  }

  return Object.fromEntries(
    Object.entries(next).map(([key, value]) => [key, Math.max(5, Math.min(50, value))])
  );
}

function mapLink(property) {
  return { path: '/map', query: { propertyId: property.id } };
}

function thumbnailStyle(property) {
  return property.thumbnailUrl ? { backgroundImage: `url('${property.thumbnailUrl}')` } : {};
}

// 자동 막대 채움 비율(%). 썸이 없으니 값만큼 끝까지(둥근 끝) 채운다.
function meterPct(value) {
  return Math.min(100, Math.max(0, (Number(value) / 50) * 100));
}

// 수동 슬라이더 채움 막대의 너비 = 썸 중심 위치.
// 썸은 양 끝에서 트랙 안에 머물러 이동폭이 (트랙폭 - 썸너비)이므로,
// 채움 끝(둥근) = 썸반지름(7.5px) + 비율 * (100% - 썸너비 15px) → 썸이 채움 끝에 딱 붙는다.
function fillWidth(value) {
  const frac = Math.min(1, Math.max(0, Number(value) / 50));
  return `calc(7.5px + ${frac} * (100% - 15px))`;
}

function propertySummary(property) {
  return [
    [property.sido, property.sigungu, property.eupmyeondong].filter(Boolean).join(' '),
    propertyTypeLabel(property.propertyType),
    property.areaM2 ? `${Number(property.areaM2).toFixed(1)}m2` : null,
  ]
    .filter(Boolean)
    .join(' · ');
}

function tradeWord(code) {
  return TRADE_LABELS[code] || '매물';
}

function propertyTypeLabel(code) {
  return TYPE_LABELS[code] || '기록 부족';
}
</script>

<style scoped>
.my-analysis {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 48px;
}

.my-analysis-alert {
  margin: 0 0 18px;
  border: 1px solid #f3c4ba;
  border-radius: 10px;
  background: #fff6f4;
  color: #b42318;
  padding: 14px 16px;
}

.my-signal-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  margin: 22px 0 18px;
}

.my-signal-card,
.my-score-card,
.my-list-card {
  border: 1px solid #eceef1;
  border-radius: 12px;
  background: #fff;
}

.my-signal-card {
  position: relative;
  display: grid;
  gap: 4px;
  min-height: 78px;
  padding: 12px 16px;
}

.my-signal-card--toggle {
  padding-right: 92px;
}

.my-signal-card span,
.my-signal-card small {
  color: #6f7d90;
  font-size: 12px;
}

.my-signal-card strong {
  color: #1a1a1a;
  font-size: 19px;
  font-weight: 800;
}

.my-signal-card.is-primary {
  border-color: #cfe0f6;
  background: #f5f9ff;
}

.my-signal-card.is-primary strong {
  color: #2f7d5c;
}

.my-signal-card.is-signal-off {
  background: #fafbfc;
}

.my-signal-card.is-signal-off > span,
.my-signal-card.is-signal-off > strong,
.my-signal-card.is-signal-off > small {
  opacity: 0.56;
}

.my-signal-toggle {
  position: absolute;
  top: 14px;
  right: 14px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 30px;
  border: 1px solid #d9e2ef;
  border-radius: 999px;
  background: #f1f4f8;
  color: #7a8799;
  cursor: pointer;
  font-size: 11px;
  font-weight: 900;
  line-height: 1;
  padding: 3px 8px 3px 4px;
}

.my-signal-toggle span {
  position: relative;
  width: 32px;
  height: 18px;
  border-radius: 999px;
  background: #cfd8e5;
  transition: background-color 0.15s ease;
}

.my-signal-toggle span::after {
  position: absolute;
  top: 3px;
  left: 3px;
  width: 12px;
  height: 12px;
  border-radius: 50%;
  background: #fff;
  content: '';
  transition: transform 0.15s ease;
}

.my-signal-toggle em {
  min-width: 22px;
  font-style: normal;
  text-align: center;
}

.my-signal-toggle.is-on {
  border-color: #bfe6cf;
  background: #f1faf4;
  color: #1f6f43;
}

.my-signal-toggle.is-on span {
  background: #1f9254;
}

.my-signal-toggle.is-on span::after {
  transform: translateX(14px);
}

.my-signal-toggle:hover {
  border-color: #b8c7dc;
}

.my-signal-toggle:focus-visible {
  outline: 3px solid rgba(47, 125, 92, 0.25);
  outline-offset: 2px;
}

.my-analysis-layout {
  display: grid;
  grid-template-columns: 1fr;
  gap: 18px;
}

.my-score-card,
.my-list-card {
  padding: 24px 26px;
}

.my-score-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 18px;
  padding-top: 16px;
  border-top: 1px solid #eef1f5;
}

.my-score-actions .btn-submit {
  width: auto;
  height: 38px;
  padding: 0 22px;
  font-size: 14px;
}

.my-score-actions .btn-submit:disabled {
  cursor: not-allowed;
  opacity: 0.62;
}

.my-save-message {
  margin: 0 auto 0 0;
  color: #c0392b;
}

.my-save-message.is-ok {
  color: #2f6f4f;
}

.my-score-card {
  min-width: 0;
}

.my-score-chart {
  display: grid;
  gap: 10px;
}

/* 자동 행과 수동 행의 그리드를 동일하게 — 막대/슬라이더 위치·폭 일치 */
.my-score-row {
  display: grid;
  grid-template-columns: minmax(86px, 1fr) minmax(0, 1.5fr) 30px;
  gap: 12px;
  align-items: center;
  color: #344054;
  font-size: 13px;
}

.my-score-meter {
  height: 9px;
  border-radius: 999px;
  background: #eef1f5;
  overflow: hidden;
}

.my-score-meter i {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: #2f7d5c;
}

.my-score-val {
  color: #2f7d5c;
  font-style: normal;
  font-weight: 800;
  text-align: right;
}

/* 자동/수동 토글 */
.my-mode-toggle {
  display: inline-flex;
  gap: 2px;
  padding: 2px;
  border: 1px solid #d9e2ef;
  border-radius: 999px;
  background: #f1f4f8;
}
.my-mode-toggle button {
  border: none;
  border-radius: 999px;
  background: none;
  color: #7a8799;
  font-family: inherit;
  font-size: 12px;
  font-weight: 700;
  padding: 4px 13px;
  cursor: pointer;
  transition:
    background-color 0.15s ease,
    color 0.15s ease;
}
.my-mode-toggle button.is-on {
  background: #2f7d5c;
  color: #fff;
}
.my-mode-toggle button:focus-visible {
  outline: 3px solid rgba(47, 125, 92, 0.25);
  outline-offset: 2px;
}

/* 수동 가중치 조정 — 자동 그래프와 행간/그리드 동일하게 */
.my-score-edit {
  display: grid;
  gap: 10px;
}
.my-edit-row {
  display: grid;
  grid-template-columns: minmax(86px, 1fr) minmax(0, 1.5fr) 30px;
  gap: 12px;
  align-items: center;
  color: #344054;
  font-size: 13px;
}
/* 둥근 채움 막대(자동과 동일)를 깔고, 그 위에 투명 트랙 슬라이더(썸만)를 겹친다 */
.my-edit-track {
  position: relative;
  display: flex;
  align-items: center;
  height: 16px;
}
.my-edit-track::before {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  top: 50%;
  height: 9px;
  transform: translateY(-50%);
  border-radius: 999px;
  background: #eef1f5;
}
.my-edit-fill {
  position: absolute;
  left: 0;
  top: 50%;
  height: 9px;
  transform: translateY(-50%);
  border-radius: 999px;
  background: #2f7d5c;
}
.my-edit-range {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  margin: 0;
  -webkit-appearance: none;
  appearance: none;
  background: transparent;
  cursor: pointer;
}
.my-edit-range::-webkit-slider-runnable-track {
  height: 16px;
  background: transparent;
}
.my-edit-range::-webkit-slider-thumb {
  -webkit-appearance: none;
  appearance: none;
  margin-top: 0;
  width: 15px;
  height: 15px;
  box-sizing: border-box;
  border-radius: 50%;
  background: #2f7d5c;
  border: 2px solid #fff;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.25);
}
.my-edit-range::-moz-range-track {
  height: 16px;
  background: transparent;
}
.my-edit-range::-moz-range-thumb {
  width: 15px;
  height: 15px;
  box-sizing: border-box;
  border: 2px solid #fff;
  border-radius: 50%;
  background: #2f7d5c;
}
.my-edit-val {
  color: #2f7d5c;
  font-style: normal;
  font-weight: 800;
  text-align: right;
}

.my-activity-grid,
.my-list-card {
  margin-top: 18px;
}

.my-list-card.is-signal-off {
  background: #fafbfc;
}

.my-list-card.is-signal-off .my-property-list,
.my-list-card.is-signal-off .my-empty {
  opacity: 0.62;
}

.my-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 18px;
}

.my-card-head .pp-card-title {
  margin: 0;
}

.my-activity-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}

.my-property-list {
  display: grid;
  gap: 10px;
}

.my-property-row {
  display: grid;
  grid-template-columns: 72px minmax(0, 1fr) auto;
  gap: 12px;
  align-items: center;
  min-height: 78px;
  border: 1px solid #edf0f5;
  border-radius: 10px;
  color: inherit;
  padding: 9px;
  text-decoration: none;
}

.my-property-row:hover,
.my-property-row:focus-visible {
  border-color: #cfe0f6;
  background: #f8fbff;
}

.my-row-thumb {
  width: 72px;
  height: 58px;
  border-radius: 8px;
  background: #e9eef5;
  background-position: center;
  background-size: cover;
}

.my-property-row strong {
  display: block;
  overflow: hidden;
  color: #1a1a1a;
  font-size: 14px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.my-property-row small {
  display: block;
  overflow: hidden;
  margin-top: 5px;
  color: #6b778b;
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.my-property-row em {
  border-radius: 999px;
  background: #eef7f1;
  color: #2f7d5c;
  font-size: 12px;
  font-style: normal;
  font-weight: 800;
  padding: 5px 9px;
}

.my-empty {
  margin: 0;
  border: 1px solid #e4e9f1;
  border-radius: 10px;
  background: #f8fafc;
  color: #60708a;
  padding: 24px;
  text-align: center;
}

.my-more {
  color: #2f7d5c;
  font-size: 13px;
  font-weight: 700;
}

.my-more:hover,
.my-more:focus-visible {
  text-decoration: underline;
}

@media (max-width: 1024px) {
  .my-signal-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .my-activity-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 720px) {
  .my-analysis {
    padding: 0 20px;
  }

  .my-signal-grid {
    grid-template-columns: 1fr;
  }

  .my-analysis-layout {
    grid-template-columns: 1fr;
  }

  .my-score-card,
  .my-list-card {
    padding: 20px;
  }

  .my-property-row {
    grid-template-columns: 60px minmax(0, 1fr);
  }

  .my-property-row em {
    justify-self: start;
    grid-column: 2;
  }

  .my-row-thumb {
    width: 60px;
    height: 54px;
  }
}
</style>
