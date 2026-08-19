<template>
  <!-- ===== PAGE HERO ===== -->
  <section class="page-hero board-hero">
    <div class="page-hero-overlay"></div>
    <svg class="board-deco" viewBox="0 0 200 200" fill="none" aria-hidden="true">
      <rect
        x="34"
        y="60"
        width="58"
        height="90"
        rx="8"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="6"
      />
      <rect
        x="108"
        y="60"
        width="58"
        height="90"
        rx="8"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="6"
      />
      <line
        x1="100"
        y1="40"
        x2="100"
        y2="170"
        stroke="rgba(255,255,255,0.18)"
        stroke-width="5"
        stroke-linecap="round"
      />
    </svg>
    <div class="page-hero-inner">
      <p class="page-hero-label">COMPARE</p>
      <h2 class="page-hero-title">매물 비교</h2>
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
        <span>매물</span>
        <span class="bc-sep">›</span>
        <span class="bc-current">매물 비교</span>
      </div>
    </div>
  </section>

  <!-- ===== CONTENT ===== -->
  <main class="board">
    <div class="board-inner">
      <p v-if="errorMessage" class="reg-access-note" role="alert">{{ errorMessage }}</p>
      <p v-else-if="loading" class="reg-access-note">불러오는 중…</p>

      <template v-else-if="items.length === 2">
        <!-- 두 매물 헤더 -->
        <div class="cmp-grid">
          <div v-for="(it, i) in items" :key="i" class="cmp-head">
            <span class="cmp-tag">{{ tradeLabel(it.prop.tradeType) }}</span>
            <h3 class="cmp-name">{{ it.prop.title }}</h3>
            <p class="cmp-addr">{{ locationOf(it.prop) }}</p>
            <p class="cmp-price">{{ priceLabel(it.prop) }}</p>
            <PetPolicyBadge :policy="it.prop.petPolicy" />
            <p class="cmp-score">
              펫자리 적합도 <strong>{{ scoreText(it.prop, it.score) }}</strong>
              <span
                v-if="petAllowedValue(it.prop.petPolicy) === true && it.score?.grade"
                class="cmp-grade"
                >{{ it.score.grade }}</span
              >
            </p>
          </div>
        </div>

        <!-- 비교 표 -->
        <div class="pp-card">
          <h3 class="pp-card-title">항목별 비교 <span class="pp-card-sub">유리한 값 강조</span></h3>
          <table class="pp-compare cmp-table">
            <thead>
              <tr>
                <th>항목</th>
                <th>{{ items[0].prop.title }}</th>
                <th>{{ items[1].prop.title }}</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in rows" :key="row.key">
                <td class="cmp-k">{{ row.label }}</td>
                <td :class="{ 'cmp-better': row.better === 0 }">{{ row.a }}</td>
                <td :class="{ 'cmp-better': row.better === 1 }">{{ row.b }}</td>
              </tr>
            </tbody>
          </table>
          <p class="pp-access-note">
            ★ 펫자리 적합도는 등록된 정책과 주변 데이터를 바탕으로 한 참고 지표입니다. 실제 허용
            조건은 계약 전에 확인하세요.
          </p>
        </div>

        <div class="cmp-actions">
          <RouterLink to="/map" class="btn-line">← 매물 탐색으로</RouterLink>
        </div>
      </template>

      <p v-else class="reg-access-note">
        비교할 매물이 충분하지 않습니다. 매물 탐색에서 매물 2개를 선택해 비교해주세요.
      </p>
    </div>
  </main>
</template>

<script setup>
import { computed, ref, watch } from 'vue';
import { useRoute } from 'vue-router';
import { apiFetch } from '../api';
import PetPolicyBadge from '../components/PetPolicyBadge.vue';
import { CATEGORY_META, normalizeCategoryList } from '../utils/pet-fit-score';
import { petAllowedValue, petPolicyStatus, petSizeLabel, petTypeLabels } from '../utils/pet-policy';
import { formatKrw } from '../utils/price';

const route = useRoute();

const TYPE_LABELS = {
  APARTMENT: '아파트',
  OFFICETEL: '오피스텔',
  VILLA: '빌라·연립',
  HOUSE: '단독·다가구',
  ROOM: '원룸',
  OTHER: '상가·사무실',
};
const TRADE_LABELS = { JEONSE: '전세', MONTHLY_RENT: '월세', SALE: '매매' };

const items = ref([]);
const loading = ref(false);
const errorMessage = ref('');

function tradeLabel(t) {
  return TRADE_LABELS[t] || t || '-';
}
function typeLabel(t) {
  return TYPE_LABELS[t] || t || '-';
}
function locationOf(p) {
  return [p.sido, p.sigungu, p.eupmyeondong].filter(Boolean).join(' ') || p.address || '-';
}
function priceLabel(p) {
  if (p.tradeType === 'SALE') {
    return `매매 ${formatKrw(p.saleAmount)}`;
  }
  if (p.tradeType === 'MONTHLY_RENT') {
    return `월세 ${formatKrw(p.depositAmount)} / ${formatKrw(p.monthlyRent)}`;
  }
  return `전세 ${formatKrw(p.depositAmount)}`;
}
function priceValue(p) {
  if (p.tradeType === 'SALE') {
    return Number(p.saleAmount) || Infinity;
  }
  return Number(p.depositAmount) || Infinity;
}
function scoreText(property, score) {
  const policyStatus = petPolicyStatus(property.petPolicy);
  if (policyStatus.key !== 'allowed') {
    return policyStatus.label;
  }
  return score && score.calculated && score.total !== null
    ? `${Math.round(score.total)}점`
    : '미산정';
}

function comparableScore(property, score) {
  return petAllowedValue(property.petPolicy) === true ? score?.total : null;
}

// 점수: 낮을수록 좋은 항목(가격·관리비)은 better=낮은 쪽, 높을수록 좋은 항목은 better=높은 쪽
function betterBy(a, b, higherIsBetter) {
  const na = Number(a);
  const nb = Number(b);
  if (!Number.isFinite(na) || !Number.isFinite(nb) || na === nb) {
    return -1;
  }
  if (higherIsBetter) {
    return na > nb ? 0 : 1;
  }
  return na < nb ? 0 : 1;
}

function categoryScore(property, score, key) {
  if (petAllowedValue(property.petPolicy) !== true) {
    return null;
  }
  const c = (score?.categories || []).find((x) => x.key === key);
  return c && c.available && c.score !== null ? c.score : null;
}

const rows = computed(() => {
  if (items.value.length !== 2) {
    return [];
  }
  const [x, y] = items.value;
  const a = x.prop;
  const b = y.prop;
  const sa = x.score;
  const sb = y.score;
  const out = [];
  const push = (key, label, av, bv, better) => out.push({ key, label, a: av, b: bv, better });

  push('type', '건물 종류', typeLabel(a.propertyType), typeLabel(b.propertyType), -1);
  push('trade', '거래 유형', tradeLabel(a.tradeType), tradeLabel(b.tradeType), -1);
  push(
    'price',
    '가격',
    priceLabel(a),
    priceLabel(b),
    a.tradeType === b.tradeType ? betterBy(priceValue(a), priceValue(b), false) : -1
  );
  push(
    'area',
    '전용면적',
    a.areaM2 ? `${Number(a.areaM2)}㎡` : '-',
    b.areaM2 ? `${Number(b.areaM2)}㎡` : '-',
    betterBy(a.areaM2, b.areaM2, true)
  );
  push(
    'floor',
    '층',
    a.floor !== null && a.floor !== undefined
      ? `${a.floor}층${a.totalFloors ? '/' + a.totalFloors : ''}`
      : '-',
    b.floor !== null && b.floor !== undefined
      ? `${b.floor}층${b.totalFloors ? '/' + b.totalFloors : ''}`
      : '-',
    -1
  );
  push(
    'rooms',
    '방/욕실',
    `${a.roomCount ?? '-'} / ${a.bathroomCount ?? '-'}`,
    `${b.roomCount ?? '-'} / ${b.bathroomCount ?? '-'}`,
    -1
  );
  push(
    'maint',
    '관리비',
    a.maintenanceFee ? formatKrw(a.maintenanceFee) : '-',
    b.maintenanceFee ? formatKrw(b.maintenanceFee) : '-',
    betterBy(a.maintenanceFee || Infinity, b.maintenanceFee || Infinity, false)
  );
  push('loc', '위치', locationOf(a), locationOf(b), -1);
  push(
    'pet-policy',
    '반려동물 동반 정책',
    petPolicyStatus(a.petPolicy).label,
    petPolicyStatus(b.petPolicy).label,
    -1
  );
  push(
    'pet-types',
    '허용 동물',
    petAllowedValue(a.petPolicy) === true
      ? petTypeLabels(a.petPolicy.allowedPetTypes).join('·') || '확인 필요'
      : '-',
    petAllowedValue(b.petPolicy) === true
      ? petTypeLabels(b.petPolicy.allowedPetTypes).join('·') || '확인 필요'
      : '-',
    -1
  );
  push(
    'pet-size',
    '허용 크기',
    petAllowedValue(a.petPolicy) === true ? petSizeLabel(a.petPolicy.maxPetSize) : '-',
    petAllowedValue(b.petPolicy) === true ? petSizeLabel(b.petPolicy.maxPetSize) : '-',
    -1
  );
  push(
    'pet-fit',
    '펫자리 적합도 ★',
    scoreText(a, sa),
    scoreText(b, sb),
    betterBy(comparableScore(a, sa), comparableScore(b, sb), true)
  );
  for (const c of CATEGORY_META) {
    const ca = categoryScore(a, sa, c.key);
    const cb = categoryScore(b, sb, c.key);
    push(
      `cat-${c.key}`,
      `${c.label} 점수`,
      ca === null ? '-' : `${Math.round(ca)}점`,
      cb === null ? '-' : `${Math.round(cb)}점`,
      betterBy(ca, cb, true)
    );
  }
  push('review', '후기 수', `${a.reviewCount ?? 0}건`, `${b.reviewCount ?? 0}건`, -1);
  return out;
});

async function loadOne(id) {
  const prop = await apiFetch(`/properties/${id}`);
  let score = null;
  try {
    score = await apiFetch(`/properties/${id}/pet-fit-score`);
    score.categories = normalizeCategoryList(score.categories);
  } catch {
    score = null;
  }
  return { prop, score };
}

async function load() {
  const raw = String(route.query.ids || '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);
  if (raw.length < 2) {
    items.value = [];
    return;
  }
  loading.value = true;
  errorMessage.value = '';
  try {
    items.value = await Promise.all(raw.slice(0, 2).map(loadOne));
  } catch (error) {
    errorMessage.value = error.message || '매물 정보를 불러오지 못했습니다.';
    items.value = [];
  } finally {
    loading.value = false;
  }
}

watch(() => route.query.ids, load, { immediate: true });
</script>

<style scoped>
.cmp-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
  margin-bottom: 22px;
}
.cmp-head {
  border: 1px solid #e7e9ee;
  border-radius: 12px;
  padding: 20px;
  background: #fff;
}
.cmp-tag {
  display: inline-block;
  font-size: 12px;
  font-weight: 700;
  color: #2f7d5c;
  background: #eef7f1;
  border-radius: 6px;
  padding: 3px 9px;
}
.cmp-name {
  font-size: 19px;
  font-weight: 800;
  margin: 10px 0 4px;
  color: #1f2530;
}
.cmp-addr {
  font-size: 13px;
  color: #8a8f98;
}
.cmp-price {
  font-size: 17px;
  font-weight: 800;
  color: #c85f3d;
  margin-top: 10px;
}
.cmp-score {
  font-size: 13px;
  color: #5a616b;
  margin-top: 6px;
}
.cmp-score strong {
  color: #1f2530;
}
.cmp-grade {
  margin-left: 6px;
  font-weight: 700;
  color: #2f6f4f;
}
.cmp-table td,
.cmp-table th {
  text-align: center;
}
.cmp-table .cmp-k {
  text-align: left;
  color: #5a616b;
  font-weight: 600;
}
.cmp-table .cmp-better {
  background: #f0f7f2;
  color: #1f7a48;
  font-weight: 800;
}
.cmp-actions {
  margin-top: 18px;
}
@media (max-width: 640px) {
  .cmp-grid {
    grid-template-columns: 1fr;
  }
}
</style>
