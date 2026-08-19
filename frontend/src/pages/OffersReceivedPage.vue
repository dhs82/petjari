<template>
  <!-- ===== PAGE HERO ===== -->
  <section class="page-hero board-hero">
    <div class="page-hero-overlay"></div>
    <svg class="board-deco" viewBox="0 0 200 200" fill="none" aria-hidden="true">
      <rect
        x="46"
        y="56"
        width="108"
        height="80"
        rx="8"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="6"
      />
      <path
        d="M46 70l54 36 54-36"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="6"
        stroke-linecap="round"
        stroke-linejoin="round"
      />
      <circle cx="150" cy="60" r="16" fill="rgba(224,86,59,0.85)" />
    </svg>
    <div class="page-hero-inner">
      <p class="page-hero-label">OWNER</p>
      <h2 class="page-hero-title">받은 제안</h2>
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
        <span>내 매물</span>
        <span class="bc-sep">›</span>
        <span class="bc-current">받은 제안</span>
      </div>
    </div>
  </section>

  <!-- ===== CONTENT ===== -->
  <main class="board">
    <div class="rec">
      <p v-if="message" class="reg-access-note" role="alert" :style="{ color: messageColor }">
        {{ message }}
      </p>

      <p v-if="!loading && myProperties.length === 0" class="recv-foot-note">
        집주인 직접 등록한 매물이 없습니다. 매물 등록 시 "집주인 직접 등록 · 제안 받기"로 올리면
        여러 중개사의 제안을 받을 수 있습니다.
      </p>

      <template v-if="selectedProperty">
        <!-- 여러 매물이면 매물 선택 -->
        <div v-if="myProperties.length > 1" class="rec-result-head">
          <p class="rec-count">내 매물 선택</p>
          <select v-model="selectedPropertyId" class="list-sort" aria-label="매물 선택">
            <option v-for="p in myProperties" :key="p.id" :value="p.id">{{ p.title }}</option>
          </select>
        </div>

        <!-- 내 매물 요약 -->
        <div class="recv-mine">
          <div class="recv-mine-thumb" :style="thumbStyle"></div>
          <div class="recv-mine-info">
            <p class="recv-mine-name">
              {{ selectedProperty.title }}
              <span class="st" :class="selectedProperty.accepting_offers ? 'st-live' : 'st-done'">
                {{ selectedProperty.accepting_offers ? '제안 받는 중' : '제안 마감' }}
              </span>
            </p>
            <p class="recv-mine-meta">{{ summaryMeta }}</p>
            <p v-if="summaryReq" class="recv-mine-req">요청: {{ summaryReq }}</p>
          </div>
          <div class="recv-mine-count">
            <span class="rc-num">{{ offers.length }}</span>
            <span class="rc-lbl">받은 제안</span>
          </div>
        </div>

        <!-- 결과 헤더 -->
        <div class="rec-result-head">
          <p class="rec-count">
            중개사 제안 <strong>{{ offers.length }}</strong
            >건 · 비교 후 선택하세요
          </p>
          <select v-model="sortMode" class="list-sort" aria-label="제안 정렬">
            <option value="recommend">추천순</option>
            <option value="fee">낮은 중개보수순</option>
            <option value="price">높은 거래가순</option>
          </select>
        </div>

        <!-- 받은 제안 목록 -->
        <p v-if="!loading && offers.length === 0" class="recv-foot-note">
          아직 받은 제안이 없습니다.
        </p>
        <div class="recv-list">
          <div
            v-for="(offer, index) in sortedOffers"
            :key="offer.id"
            class="recv-card"
            :class="{ best: isBest(offer, index), 'is-selected': offer.status === 'SELECTED' }"
          >
            <div v-if="isBest(offer, index)" class="recv-badge">펫자리 추천</div>
            <div class="recv-card-head">
              <div class="recv-agency">
                <div class="ag-avatar"></div>
                <div>
                  <p class="recv-ag-name">{{ offer.agency }}</p>
                  <p class="recv-ag-sub">{{ offer.sub }}</p>
                </div>
              </div>
              <span class="recv-time">{{ offer.time }}</span>
            </div>
            <div class="recv-figures">
              <div class="rf">
                <span class="rf-k">제안 거래가</span><span class="rf-v">{{ offer.price }}</span>
              </div>
              <div class="rf">
                <span class="rf-k">중개보수</span><span class="rf-v accent">{{ offer.fee }}</span>
              </div>
              <div class="rf">
                <span class="rf-k">정책 확인 방문</span
                ><span class="rf-v" :class="offer.visitClass">{{ offer.visit }}</span>
              </div>
            </div>
            <p v-if="offer.msg" class="recv-msg">{{ offer.msg }}</p>
            <div class="recv-actions">
              <button
                type="button"
                class="btn-cancel recv-reject"
                :disabled="busy || offer.status === 'SELECTED'"
                @click="reject(offer.id)"
              >
                거절
              </button>
              <button
                type="button"
                class="btn-submit recv-accept"
                :disabled="busy"
                @click="accept(offer.id)"
              >
                {{ offer.status === 'SELECTED' ? '선택됨 ✓' : '이 제안 선택' }}
              </button>
            </div>
          </div>
        </div>
      </template>

      <p class="recv-foot-note">
        ⚠️ 펫자리는 매물 노출·연결만 제공하며 중개에 직접 관여하지 않습니다. 반려동물 허용 범위와
        추가 보증금·원상복구·소음 관련 특약은 선택한 중개사와 계약 전에 확인하세요.
      </p>
    </div>
  </main>
</template>

<script setup>
import { computed, ref, watch } from 'vue';
import { apiFetch } from '../api';
import { formatOfferAmount } from '../utils/offer-price';
import { formatKrw } from '../utils/price';

const TYPE_LABELS = {
  APARTMENT: '아파트',
  OFFICETEL: '오피스텔',
  VILLA: '빌라·연립',
  HOUSE: '단독·다가구',
  ROOM: '원룸',
  OTHER: '상가·사무실',
};
const TRADE_LABELS = { JEONSE: '전세', MONTHLY_RENT: '월세', SALE: '매매' };
const DEFAULT_THUMB = 'linear-gradient(135deg, #dff1eb 0%, #f5dfd6 100%)';

const loading = ref(false);
const busy = ref(false);
const message = ref('');
const messageType = ref('error');
const messageColor = computed(() => (messageType.value === 'success' ? '#2f6f4f' : '#c0392b'));

const myProperties = ref([]);
const selectedPropertyId = ref(null);
const rawOffers = ref([]);
const sortMode = ref('recommend');

const selectedProperty = computed(
  () => myProperties.value.find((p) => p.id === selectedPropertyId.value) || null
);

function priceLabel(row) {
  return `${TRADE_LABELS[row.trade_type] || row.trade_type || ''} ${formatOfferAmount(row)}`.trim();
}

const summaryMeta = computed(() => {
  const p = selectedProperty.value;
  if (!p) {
    return '';
  }
  const type = TYPE_LABELS[p.property_type] || p.property_type || '';
  const area = p.area_m2 ? `${Number(p.area_m2)}㎡` : '';
  const floor = p.floor !== null && p.floor !== undefined ? `${p.floor}층` : '';
  const price = `희망 ${priceLabel(p)}`;
  return [
    `${p.sigungu || ''} ${p.eupmyeondong || ''}`.trim(),
    `${type} ${area}`.trim(),
    floor,
    price,
  ]
    .filter(Boolean)
    .join(' · ');
});

const summaryReq = computed(() => {
  const v = selectedProperty.value?.requested_conditions;
  if (!v) {
    return '';
  }
  return String(v)
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean)
    .join(' · ');
});

const thumbStyle = computed(() => ({
  backgroundImage: selectedProperty.value?.thumbnail
    ? `url('${selectedProperty.value.thumbnail}')`
    : DEFAULT_THUMB,
}));

function relTime(value) {
  if (value === null || value === undefined) {
    return '';
  }
  const d = new Date(typeof value === 'number' ? value : String(value));
  if (Number.isNaN(d.getTime())) {
    return '';
  }
  const diff = Date.now() - d.getTime();
  const min = Math.floor(diff / 60000);
  if (min < 1) {
    return '방금 전';
  }
  if (min < 60) {
    return `${min}분 전`;
  }
  const hr = Math.floor(min / 60);
  if (hr < 24) {
    return `${hr}시간 전`;
  }
  const day = Math.floor(hr / 24);
  if (day === 1) {
    return '어제';
  }
  if (day < 7) {
    return `${day}일 전`;
  }
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

function agentSub(row) {
  const parts = [];
  if (Number.isFinite(Number(row.career_years)) && row.career_years !== null) {
    parts.push(`중개경력 ${row.career_years}년`);
  }
  if (Number.isFinite(Number(row.deal_count)) && row.deal_count !== null) {
    parts.push(`거래 ${Number(row.deal_count).toLocaleString()}건`);
  }
  if (Number.isFinite(Number(row.rating)) && row.rating !== null) {
    parts.push(`★ ${row.rating}`);
  }
  return parts.length ? parts.join(' · ') : '펫자리 등록 중개사';
}

function feeLabel(row) {
  if (row.brokerage_fee_rate === null || row.brokerage_fee_rate === undefined) {
    return '협의';
  }
  const rate = Number(row.brokerage_fee_rate);
  const base = Number(row.offer_amount) || 0;
  const feeWon = Math.round(base * (rate / 100));
  return feeWon > 0 ? `${rate}% (${formatKrw(feeWon)})` : `${rate}%`;
}

function visitView(code) {
  if (code === 'POSSIBLE') {
    return { text: '방문 가능 ✓', cls: '' };
  }
  if (code === 'IMPOSSIBLE') {
    return { text: '불가', cls: 'muted' };
  }
  return { text: '협의', cls: 'muted' };
}

const offers = computed(() =>
  rawOffers.value
    .filter((o) => o.status !== 'REJECTED')
    .map((o) => {
      const visit = visitView(o.petPolicyVisit ?? o.pet_policy_visit);
      return {
        id: o.id,
        status: o.status,
        agency: o.office_name || o.agent_name || '중개사',
        sub: agentSub(o),
        time: relTime(o.created_at),
        price: priceLabel(o),
        fee: feeLabel(o),
        visit: visit.text,
        visitClass: visit.cls,
        msg: o.message ? `"${o.message}"` : '',
        feeRate: o.brokerage_fee_rate === null ? Infinity : Number(o.brokerage_fee_rate),
        amount: Number(o.offer_amount) || 0,
      };
    })
);

const sortedOffers = computed(() => {
  const list = [...offers.value];
  if (sortMode.value === 'fee') {
    list.sort((a, b) => a.feeRate - b.feeRate);
  } else if (sortMode.value === 'price') {
    list.sort((a, b) => b.amount - a.amount);
  }
  // recommend: 백엔드 정렬(선택됨 우선, 낮은 중개보수) 유지
  return list;
});

function isBest(offer, index) {
  return sortMode.value === 'recommend' && index === 0 && offer.status === 'PENDING';
}

async function loadProperties() {
  loading.value = true;
  message.value = '';
  try {
    myProperties.value = await apiFetch('/offers/received');
    if (myProperties.value.length > 0) {
      const stillThere = myProperties.value.some((p) => p.id === selectedPropertyId.value);
      if (!stillThere) {
        selectedPropertyId.value = myProperties.value[0].id;
      }
    } else {
      selectedPropertyId.value = null;
      rawOffers.value = [];
    }
  } catch (error) {
    message.value = error.message || '내 매물을 불러오지 못했습니다.';
  } finally {
    loading.value = false;
  }
}

async function loadOffers() {
  if (!selectedPropertyId.value) {
    rawOffers.value = [];
    return;
  }
  try {
    rawOffers.value = await apiFetch(`/offers/received/${selectedPropertyId.value}`);
  } catch (error) {
    rawOffers.value = [];
    message.value = error.message || '받은 제안을 불러오지 못했습니다.';
  }
}

async function accept(offerId) {
  busy.value = true;
  message.value = '';
  try {
    await apiFetch(`/offers/${offerId}/select`, { method: 'POST' });
    messageType.value = 'success';
    message.value = '제안을 선택했습니다. 선택한 중개사와 거래를 진행하세요.';
    await loadProperties();
    await loadOffers();
  } catch (error) {
    messageType.value = 'error';
    message.value = error.message || '제안 선택에 실패했습니다.';
  } finally {
    busy.value = false;
  }
}

async function reject(offerId) {
  busy.value = true;
  message.value = '';
  try {
    await apiFetch(`/offers/${offerId}/reject`, { method: 'POST' });
    await loadOffers();
  } catch (error) {
    messageType.value = 'error';
    message.value = error.message || '제안 거절에 실패했습니다.';
  } finally {
    busy.value = false;
  }
}

watch(selectedPropertyId, loadOffers);

loadProperties();
</script>
