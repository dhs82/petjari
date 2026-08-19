<template>
  <!-- ===== PAGE HERO ===== -->
  <section class="page-hero board-hero">
    <div class="page-hero-overlay"></div>
    <svg class="board-deco" viewBox="0 0 200 200" fill="none" aria-hidden="true">
      <path
        d="M40 150l40-40 30 24 50-60"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="6"
        stroke-linecap="round"
        stroke-linejoin="round"
      />
      <circle cx="160" cy="74" r="8" fill="rgba(255,255,255,0.25)" />
      <path
        d="M30 60h40M30 80h26"
        stroke="rgba(255,255,255,0.16)"
        stroke-width="5"
        stroke-linecap="round"
      />
    </svg>
    <div class="page-hero-inner">
      <p class="page-hero-label">BROKER</p>
      <h2 class="page-hero-title">반려동물 중개 제안</h2>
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
        <span>거래</span>
        <span class="bc-sep">›</span>
        <span class="bc-current">반려동물 중개 제안</span>
      </div>
    </div>
  </section>

  <!-- ===== CONTENT ===== -->
  <main class="board">
    <div class="board-inner">
      <p class="reg-lawnote">
        <svg
          viewBox="0 0 24 24"
          width="16"
          height="16"
          fill="none"
          stroke="currentColor"
          stroke-width="1.8"
        >
          <circle cx="12" cy="12" r="9" />
          <line x1="12" y1="8" x2="12" y2="13" />
          <line x1="12" y1="16" x2="12" y2="16" />
        </svg>
        <span>
          집주인이 직접 올린 매물에
          <strong>거래가·중개보수·반려동물 정책 확인 방문·계약 특약 협의</strong>를 제안하세요.
          집주인은 조건을 비교해 한 곳을 선택합니다.
        </span>
      </p>

      <p v-if="message" class="reg-access-note" role="alert" :style="{ color: messageColor }">
        {{ message }}
      </p>

      <!-- 탭 -->
      <div class="press-tabs">
        <button
          class="tab"
          :class="{ 'is-active': tab === 'available' }"
          @click="tab = 'available'"
        >
          제안 가능한 매물
        </button>
        <button class="tab" :class="{ 'is-active': tab === 'sent' }" @click="tab = 'sent'">
          내가 보낸 제안
        </button>
      </div>

      <!-- 제안 가능한 매물 -->
      <div v-show="tab === 'available'" class="offer-pane">
        <p v-if="!loading && availableCards.length === 0" class="recv-foot-note">
          현재 제안을 받는 집주인 직접 매물이 없습니다.
        </p>
        <div class="offer-cards">
          <div v-for="card in availableCards" :key="card.id" class="offer-card">
            <div class="ofc-top">
              <span class="ofc-tag">{{ card.mine ? '내 매물' : '집주인 직접' }}</span>
              <span class="ofc-compete">경쟁 제안 {{ card.compete }}건</span>
            </div>
            <h4 class="ofc-name">{{ card.name }}</h4>
            <p class="ofc-meta">{{ card.meta }}</p>
            <p class="ofc-price">{{ card.price }}</p>
            <div class="ofc-req">
              <span v-for="r in card.reqs" :key="r">{{ r }}</span>
            </div>
            <button type="button" class="btn-submit ofc-btn" @click="openModal(card)">
              {{ card.myOffered ? '제안 수정' : '제안하기' }}
            </button>
          </div>
        </div>
      </div>

      <!-- 내가 보낸 제안 -->
      <div v-show="tab === 'sent'" class="offer-pane">
        <p v-if="!loading && sentRows.length === 0" class="recv-foot-note">
          아직 보낸 제안이 없습니다.
        </p>
        <table v-else class="board-table">
          <thead>
            <tr>
              <th>매물</th>
              <th>제안 거래가</th>
              <th>중개보수</th>
              <th>정책 확인 방문</th>
              <th>상태</th>
              <th>보낸일</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in sentRows" :key="row.id">
              <td class="col-title">{{ row.title }}</td>
              <td>{{ row.priceLabel }}</td>
              <td>{{ row.feeLabel }}</td>
              <td>{{ row.visitLabel }}</td>
              <td>
                <span class="st" :class="row.statusClass">{{ row.statusLabel }}</span>
              </td>
              <td class="col-date">{{ row.dateLabel }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </main>

  <!-- ===== 제안 모달 ===== -->
  <div v-show="modalOpen" class="modal-overlay" @click.self="modalOpen = false">
    <div class="modal">
      <div class="modal-head">
        <h3>
          제안하기 — <span>{{ modalTarget }}</span>
        </h3>
        <button type="button" class="modal-close" aria-label="닫기" @click="modalOpen = false">
          <svg
            viewBox="0 0 24 24"
            width="20"
            height="20"
            fill="none"
            stroke="currentColor"
            stroke-width="1.8"
          >
            <line x1="6" y1="6" x2="18" y2="18" />
            <line x1="18" y1="6" x2="6" y2="18" />
          </svg>
        </button>
      </div>
      <div class="modal-body">
        <div class="reg-grid">
          <div class="reg-field">
            <label class="pp-label" for="of-price">
              {{ selectedTradeType === 'MONTHLY_RENT' ? '제안 보증금' : '제안 거래가' }} (만원)
            </label>
            <input
              id="of-price"
              v-model="formPrice"
              type="number"
              min="1"
              class="form-input"
              :placeholder="selectedTradeType === 'MONTHLY_RENT' ? '예: 1000' : '예: 26000'"
            />
          </div>
          <div v-if="selectedTradeType === 'MONTHLY_RENT'" class="reg-field">
            <label class="pp-label" for="of-monthly-rent">제안 월세 (만원, 선택)</label>
            <input
              id="of-monthly-rent"
              v-model="formMonthlyRent"
              type="number"
              min="0"
              class="form-input"
              placeholder="예: 80"
            />
          </div>
        </div>
        <div class="reg-grid">
          <div class="reg-field">
            <label class="pp-label" for="of-fee">중개보수 (%)</label>
            <input
              id="of-fee"
              v-model="formFee"
              type="number"
              step="0.01"
              min="0"
              max="99.99"
              class="form-input"
              placeholder="예: 0.3"
            />
          </div>
          <div class="reg-field">
            <label class="pp-label">반려동물 정책 확인 방문</label>
            <div class="pp-seg">
              <button
                v-for="v in visitOptions"
                :key="v.label"
                type="button"
                class="seg"
                :class="{ 'is-on': visit === v.code }"
                @click="visit = v.code"
              >
                {{ v.label }}
              </button>
            </div>
          </div>
        </div>
        <div class="reg-field">
          <label class="pp-label" for="of-msg">집주인에게 남길 메시지</label>
          <textarea
            id="of-msg"
            v-model="formMessage"
            class="reg-textarea"
            style="min-height: 120px"
            maxlength="1000"
            placeholder="허용 동물·크기·마릿수 확인 방식과 계약 특약 협의 계획을 적어 주세요."
          ></textarea>
        </div>
      </div>
      <div class="modal-foot">
        <button type="button" class="btn-cancel" @click="modalOpen = false">취소</button>
        <button type="button" class="btn-submit" :disabled="sending" @click="sendOffer">
          {{ sending ? '전송 중...' : '제안 보내기' }}
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue';
import { apiFetch } from '../api';
import { auth } from '../stores/auth';
import { isAdmin } from '../utils/auth-role';
import { formatOfferAmount } from '../utils/offer-price';

const TYPE_LABELS = {
  APARTMENT: '아파트',
  OFFICETEL: '오피스텔',
  VILLA: '빌라·연립',
  HOUSE: '단독·다가구',
  ROOM: '원룸',
  OTHER: '상가·사무실',
};
const TRADE_LABELS = { JEONSE: '전세', MONTHLY_RENT: '월세', SALE: '매매' };
const VISIT_LABELS = { POSSIBLE: '가능', NEGOTIABLE: '협의', IMPOSSIBLE: '불가' };
const visitOptions = [
  { code: 'POSSIBLE', label: '가능' },
  { code: 'NEGOTIABLE', label: '협의' },
  { code: 'IMPOSSIBLE', label: '불가' },
];

const tab = ref('available');
const loading = ref(false);
const message = ref('');
const messageType = ref('error');
const messageColor = computed(() => (messageType.value === 'success' ? '#2f6f4f' : '#c0392b'));

const availableCards = ref([]);
const sentRows = ref([]);

const modalOpen = ref(false);
const modalTarget = ref('매물');
const selectedPropertyId = ref(null);
const selectedTradeType = ref(null);
const visit = ref('POSSIBLE');
const formPrice = ref('');
const formMonthlyRent = ref('');
const formFee = ref('');
const formMessage = ref('');
const sending = ref(false);

function metaOf(row) {
  const type = TYPE_LABELS[row.property_type] || row.property_type || '';
  const area = row.area_m2 ? `${Number(row.area_m2)}㎡` : '';
  const floor = Number.isFinite(Number(row.floor)) && row.floor !== null ? `${row.floor}층` : '';
  return [`${row.sigungu || ''} ${row.eupmyeondong || ''}`.trim(), `${type} ${area}`.trim(), floor]
    .filter(Boolean)
    .join(' · ');
}

function conditionsOf(value) {
  if (!value) {
    return [];
  }
  return String(value)
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);
}

function formatDate(value) {
  if (value === null || value === undefined) {
    return '-';
  }
  const d = new Date(typeof value === 'number' ? value : String(value));
  if (Number.isNaN(d.getTime())) {
    return String(value).slice(0, 10);
  }
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

const STATUS_MAP = {
  PENDING: { label: '검토중', cls: 'st-wait' },
  SELECTED: { label: '선택됨', cls: 'st-ok' },
  REJECTED: { label: '거절', cls: 'st-done' },
  CLOSED: { label: '마감', cls: 'st-done' },
};

function toAvailableCard(row) {
  return {
    id: row.id,
    tradeType: row.trade_type,
    name: row.title,
    meta: metaOf(row),
    price: `희망 ${TRADE_LABELS[row.trade_type] || ''} ${formatOfferAmount(row)}`.trim(),
    compete: Number(row.competition_count) || 0,
    reqs: conditionsOf(row.requested_conditions),
    myOffered: Number(row.my_offer_count) > 0,
    mine: row.is_mine === true || row.is_mine === 1,
  };
}

function toSentRow(row) {
  const status = STATUS_MAP[row.status] || { label: row.status, cls: 'st-wait' };
  const fee =
    row.brokerage_fee_rate === null || row.brokerage_fee_rate === undefined
      ? '-'
      : `${Number(row.brokerage_fee_rate)}%`;
  return {
    id: row.id,
    title: row.title,
    priceLabel: `${TRADE_LABELS[row.trade_type] || ''} ${formatOfferAmount(row)}`.trim(),
    feeLabel: fee,
    visitLabel: VISIT_LABELS[row.petPolicyVisit ?? row.pet_policy_visit] || '-',
    statusLabel: status.label,
    statusClass: status.cls,
    dateLabel: formatDate(row.created_at),
  };
}

async function loadAll() {
  loading.value = true;
  message.value = '';
  try {
    const [available, sent] = await Promise.all([
      apiFetch('/offers/available'),
      apiFetch('/offers/sent'),
    ]);
    // 본인이 등록한 매물에는 제안할 수 없으므로 목록에서 제외한다.
    // 단, 시연(한 계정으로 등록→제안)을 위해 관리자에게는 본인 매물도 노출한다.
    const allowOwnProperty = isAdmin(auth.user);
    availableCards.value = available
      .map(toAvailableCard)
      .filter((card) => allowOwnProperty || !card.mine);
    sentRows.value = sent.map(toSentRow);
  } catch (error) {
    messageType.value = 'error';
    message.value = error.message || '제안 정보를 불러오지 못했습니다.';
  } finally {
    loading.value = false;
  }
}

function openModal(card) {
  modalTarget.value = card.name;
  selectedPropertyId.value = card.id;
  selectedTradeType.value = card.tradeType;
  visit.value = 'POSSIBLE';
  formPrice.value = '';
  formMonthlyRent.value = '';
  formFee.value = '';
  formMessage.value = '';
  modalOpen.value = true;
}

async function sendOffer() {
  if (!selectedPropertyId.value) {
    return;
  }
  const priceMan = Number(formPrice.value);
  if (!Number.isFinite(priceMan) || priceMan <= 0) {
    messageType.value = 'error';
    message.value = `${selectedTradeType.value === 'MONTHLY_RENT' ? '제안 보증금' : '제안 거래가'}을(를) 0보다 큰 숫자로 입력해주세요.`;
    return;
  }
  let monthlyRent = null;
  if (selectedTradeType.value === 'MONTHLY_RENT' && formMonthlyRent.value !== '') {
    const monthlyRentMan = Number(formMonthlyRent.value);
    if (!Number.isFinite(monthlyRentMan) || monthlyRentMan < 0) {
      messageType.value = 'error';
      message.value = '제안 월세를 0 이상의 숫자로 입력해주세요.';
      return;
    }
    monthlyRent = Math.round(monthlyRentMan * 10000);
  }
  if (formFee.value !== '') {
    const fee = Number(formFee.value);
    if (!Number.isFinite(fee) || fee < 0 || fee > 99.99) {
      messageType.value = 'error';
      message.value = '중개보수율은 0~99.99% 사이로 입력해주세요.';
      return;
    }
  }
  if (formMessage.value.trim().length > 1000) {
    messageType.value = 'error';
    message.value = '메시지는 1000자 이내로 입력해주세요.';
    return;
  }
  sending.value = true;
  try {
    await apiFetch('/offers', {
      method: 'POST',
      body: JSON.stringify({
        propertyId: selectedPropertyId.value,
        offerAmount: Math.round(priceMan * 10000),
        monthlyRent,
        brokerageFeeRate: formFee.value === '' ? null : Number(formFee.value),
        petPolicyVisit: visit.value,
        message: formMessage.value.trim() || null,
      }),
    });
    modalOpen.value = false;
    messageType.value = 'success';
    message.value = '제안을 보냈습니다.';
    await loadAll();
    tab.value = 'sent';
  } catch (error) {
    messageType.value = 'error';
    message.value = error.message || '제안 전송에 실패했습니다.';
  } finally {
    sending.value = false;
  }
}

onMounted(loadAll);
</script>
