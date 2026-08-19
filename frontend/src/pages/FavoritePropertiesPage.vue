<template>
  <!-- 관심 매물 API 연동 화면 -->
  <section class="page-hero board-hero">
    <div class="page-hero-overlay"></div>
    <svg class="board-deco" viewBox="0 0 200 200" fill="none" aria-hidden="true">
      <path
        d="M100 158s-52-33-52-72a26 26 0 0 1 52-10 26 26 0 0 1 52 10c0 39-52 72-52 72Z"
        stroke="rgba(255,255,255,0.22)"
        stroke-width="6"
        stroke-linejoin="round"
      />
    </svg>
    <div class="page-hero-inner">
      <p class="page-hero-label">MYPAGE</p>
      <h2 class="page-hero-title">관심 매물</h2>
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
        <span>마이페이지</span>
        <span class="bc-sep">›</span>
        <span class="bc-current">관심 매물</span>
      </div>
    </div>
  </section>

  <main class="board">
    <div class="rec">
      <div class="section-head section-head--left">
        <p class="section-head-light">내가 찜한</p>
        <p class="section-head-bold">관심 매물</p>
      </div>

      <p v-if="message" class="reg-access-note" role="alert" style="color: #c0392b">
        {{ message }}
      </p>

      <div class="rec-result-head">
        <p class="rec-count">
          관심 매물 <strong>{{ favorites.length }}</strong
          >건
        </p>
        <select class="list-sort" aria-label="관심 매물 정렬">
          <option>최근 저장순</option>
          <option>낮은가격순</option>
          <option>펫자리 적합도순</option>
        </select>
      </div>

      <div v-show="favorites.length" class="rec-grid-cards">
        <div v-for="p in favorites" :key="p.id" class="rec-card">
          <RouterLink
            class="rc-thumb"
            :to="mapLink(p)"
            :style="p.thumbnailUrl ? { backgroundImage: `url('${p.thumbnailUrl}')` } : null"
          >
            <span class="rc-deal">{{ dealWord(p.tradeType) }}</span>
          </RouterLink>
          <button
            class="rc-fav rc-fav-on"
            aria-label="관심 해제"
            :disabled="busyIds.has(p.id)"
            @click="remove(p)"
          >
            <svg
              viewBox="0 0 24 24"
              width="18"
              height="18"
              fill="#e0563b"
              stroke="#e0563b"
              stroke-width="1.7"
            >
              <path d="M12 21s-7-4.5-9.5-9A5 5 0 0 1 12 6a5 5 0 0 1 9.5 6c-2.5 4.5-9.5 9-9.5 9Z" />
            </svg>
          </button>
          <RouterLink class="rc-body" :to="mapLink(p)">
            <p class="rc-price">{{ tradeLabel(p) }}</p>
            <p class="rc-name">{{ p.title }}</p>
            <p class="rc-spec">{{ specLabel(p) }}</p>
            <PetPolicyBadge :policy="policyOf(p)" compact />
            <div
              v-if="petAllowedValue(policyOf(p)) === true && Number.isFinite(p.petFitScore)"
              class="rc-acc"
            >
              <span class="rc-acc-score">{{ Math.round(p.petFitScore) }}</span>
              <span class="rc-acc-label">펫자리 적합도<br />(100점 만점)</span>
            </div>
          </RouterLink>
        </div>
      </div>

      <div v-show="!favorites.length && !loading" class="fav-empty">
        <svg
          viewBox="0 0 24 24"
          width="42"
          height="42"
          fill="none"
          stroke="currentColor"
          stroke-width="1.4"
        >
          <path d="M12 21s-7-4.5-9.5-9A5 5 0 0 1 12 6a5 5 0 0 1 9.5 6c-2.5 4.5-9.5 9-9.5 9Z" />
        </svg>
        <p>아직 관심 매물이 없습니다.</p>
        <RouterLink to="/map" class="btn-submit">매물 둘러보기</RouterLink>
      </div>
    </div>
  </main>
</template>

<script setup>
import { onMounted, ref } from 'vue';
import { apiFetch } from '../api';
import PetPolicyBadge from '../components/PetPolicyBadge.vue';
import { petAllowedValue } from '../utils/pet-policy';
import { formatKrw } from '../utils/price';

const favorites = ref([]);
const loading = ref(false);
const message = ref('');
const busyIds = ref(new Set());

const TYPE_LABELS = {
  APARTMENT: '아파트',
  OFFICETEL: '오피스텔',
  VILLA: '빌라',
  HOUSE: '단독·주택',
  ROOM: '원룸',
  OTHER: '기타',
};

function policyOf(property) {
  return (
    property.petPolicy ??
    (Object.prototype.hasOwnProperty.call(property, 'petAllowed')
      ? { petAllowed: property.petAllowed }
      : null)
  );
}

function dealWord(tradeType) {
  if (tradeType === 'JEONSE') {
    return '전세';
  }
  if (tradeType === 'MONTHLY_RENT') {
    return '월세';
  }
  return '매매';
}

function tradeLabel(p) {
  if (p.tradeType === 'JEONSE') {
    return `전세 ${formatKrw(p.depositAmount)}`;
  }
  if (p.tradeType === 'MONTHLY_RENT') {
    return `월세 ${formatKrw(p.depositAmount)} / ${formatKrw(p.monthlyRent)}`;
  }
  return `매매 ${formatKrw(p.saleAmount)}`;
}

function specLabel(p) {
  return [
    TYPE_LABELS[p.propertyType] || '매물',
    p.areaM2 ? `${p.areaM2}㎡` : null,
    Number.isFinite(p.floor) ? `${p.floor}층` : null,
  ]
    .filter(Boolean)
    .join(' · ');
}

function mapLink(p) {
  return {
    path: '/map',
    query: {
      // 매물탐색에서 이 매물 위치로 지도를 이동하고 상세를 열기 위한 포커스 대상
      propertyId: p.id,
    },
  };
}

async function loadFavorites() {
  loading.value = true;
  message.value = '';
  try {
    favorites.value = await apiFetch('/favorites');
  } catch (error) {
    message.value = error.message || '관심 매물을 불러오지 못했습니다.';
  } finally {
    loading.value = false;
  }
}

function setBusy(id, value) {
  const next = new Set(busyIds.value);
  if (value) {
    next.add(id);
  } else {
    next.delete(id);
  }
  busyIds.value = next;
}

async function remove(p) {
  setBusy(p.id, true);
  message.value = '';
  try {
    await apiFetch(`/favorites/${p.id}`, { method: 'DELETE' });
    favorites.value = favorites.value.filter((item) => item.id !== p.id);
  } catch (error) {
    message.value = error.message || '관심 해제에 실패했습니다.';
  } finally {
    setBusy(p.id, false);
  }
}

onMounted(loadFavorites);
</script>
