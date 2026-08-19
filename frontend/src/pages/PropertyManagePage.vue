<template>
  <!-- 집주인·중개사가 자신이 등록한 매물을 관리하는 API 연동 -->
  <section class="page-hero board-hero">
    <div class="page-hero-overlay"></div>
    <svg class="board-deco" viewBox="0 0 200 200" fill="none" aria-hidden="true">
      <rect x="34" y="60" width="60" height="100" stroke="rgba(255,255,255,0.2)" stroke-width="6" />
      <rect
        x="106"
        y="40"
        width="60"
        height="120"
        stroke="rgba(255,255,255,0.16)"
        stroke-width="6"
      />
      <line
        x1="50"
        y1="84"
        x2="78"
        y2="84"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="5"
        stroke-linecap="round"
      />
      <line
        x1="50"
        y1="110"
        x2="78"
        y2="110"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="5"
        stroke-linecap="round"
      />
      <line
        x1="122"
        y1="70"
        x2="150"
        y2="70"
        stroke="rgba(255,255,255,0.16)"
        stroke-width="5"
        stroke-linecap="round"
      />
      <line
        x1="122"
        y1="96"
        x2="150"
        y2="96"
        stroke="rgba(255,255,255,0.16)"
        stroke-width="5"
        stroke-linecap="round"
      />
    </svg>
    <div class="page-hero-inner">
      <p class="page-hero-label">OWNER · BROKER</p>
      <h2 class="page-hero-title">내 매물 관리</h2>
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
        <span class="bc-current">내 매물 관리</span>
      </div>
    </div>
  </section>

  <main class="board">
    <div class="board-inner">
      <div v-if="!isAllowed" class="pp-card" role="status">
        <h3 class="pp-card-title">접근 권한이 없습니다.</h3>
        <p class="reg-access-note">로그인 후 자신이 등록한 매물만 관리할 수 있습니다.</p>
      </div>

      <template v-else>
        <p v-if="message" class="reg-access-note" role="alert" :style="{ color: messageColor }">
          {{ message }}
        </p>

        <!-- 요약 통계 -->
        <div class="adm-summary">
          <div class="adm-stat is-accent">
            <p class="s-k">전체 매물</p>
            <p class="s-v">{{ items.length }}<small>건</small></p>
          </div>
          <div class="adm-stat">
            <p class="s-k">노출중</p>
            <p class="s-v">{{ countBy('live') }}<small>건</small></p>
          </div>
          <div class="adm-stat">
            <p class="s-k">승인대기</p>
            <p class="s-v">{{ countBy('wait') }}<small>건</small></p>
          </div>
          <div class="adm-stat">
            <p class="s-k">거래완료</p>
            <p class="s-v">{{ countBy('done') }}<small>건</small></p>
          </div>
        </div>

        <!-- 상태 필터 -->
        <div class="board-cats">
          <button
            v-for="f in filters"
            :key="f.key"
            class="cat"
            :class="{ 'is-active': activeFilter === f.key }"
            @click="activeFilter = f.key"
          >
            {{ f.label }}
          </button>
        </div>

        <!-- 툴바 -->
        <div class="board-toolbar">
          <p class="board-total">
            전체 <strong>{{ visible.length }}</strong
            >건{{ loading ? ' · 불러오는 중…' : '' }}
          </p>
          <RouterLink to="/properties/new" class="btn-write">
            <svg
              viewBox="0 0 24 24"
              width="16"
              height="16"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
            >
              <path d="M12 5v14M5 12h14"></path>
            </svg>
            매물 등록
          </RouterLink>
        </div>

        <!-- 매물 테이블 -->
        <table class="board-table pm-table">
          <colgroup>
            <col />
            <col style="width: 140px" />
            <col style="width: 120px" />
            <col style="width: 100px" />
            <col style="width: 110px" />
            <col style="width: 110px" />
            <col style="width: 130px" />
          </colgroup>
          <thead>
            <tr>
              <th>매물</th>
              <th>거래/가격</th>
              <th>등록 방식</th>
              <th>상태</th>
              <th>최종 수정</th>
              <th>등록일</th>
              <th>관리</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="!visible.length">
              <td colspan="7" style="padding: 50px; text-align: center; color: #aaa">
                {{ loading ? '불러오는 중…' : '해당 상태의 매물이 없습니다.' }}
              </td>
            </tr>
            <tr v-for="p in visible" :key="p.id">
              <td>
                <span class="pm-cell">
                  <span
                    class="pm-thumb"
                    :style="p.thumbnailUrl ? { backgroundImage: `url('${p.thumbnailUrl}')` } : null"
                  ></span>
                  <span class="pm-info">
                    <span class="pm-title">{{ p.title }}</span>
                    <span class="pm-addr"
                      >{{ p.address || '-' }} · {{ dealWord(p.tradeType) }}</span
                    >
                  </span>
                </span>
              </td>
              <td class="pm-price">{{ tradeLabel(p) }}</td>
              <td>{{ listingTypeLabel(p.listingType) }}</td>
              <td>
                <span class="st" :class="ST_CLASS[stKey(p)]">{{ ST_LABEL[stKey(p)] }}</span>
              </td>
              <td class="col-date">{{ formatDate(p.updatedAt) }}</td>
              <td class="col-date">{{ formatDate(p.createdAt) }}</td>
              <td>
                <span class="pm-actions">
                  <button
                    v-for="a in actionsFor(stKey(p))"
                    :key="a"
                    class="tbl-btn"
                    :class="btnClass(a)"
                    :disabled="busyIds.has(p.id)"
                    @click="onAction(a, p)"
                  >
                    {{ a }}
                  </button>
                </span>
              </td>
            </tr>
          </tbody>
        </table>
      </template>
    </div>
  </main>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import { apiFetch } from '../api';
import { auth } from '../stores/auth';
import { canManageProperties } from '../utils/auth-role';
import { formatKrw } from '../utils/price';

const router = useRouter();
const items = ref([]);
const loading = ref(false);
const message = ref('');
const messageType = ref('error');
const activeFilter = ref('all');
const busyIds = ref(new Set());

const isAllowed = computed(() => canManageProperties(auth.user));
const messageColor = computed(() => (messageType.value === 'success' ? '#2f6f4f' : '#c0392b'));

const filters = [
  { key: 'all', label: '전체' },
  { key: 'live', label: '노출중' },
  { key: 'wait', label: '승인대기' },
  { key: 'done', label: '거래완료' },
  { key: 'reject', label: '반려' },
];
const ST_CLASS = { live: 'st-live', wait: 'st-wait', done: 'st-done', reject: 'st-stop' };
const ST_LABEL = { live: '노출중', wait: '승인대기', done: '거래완료', reject: '반려' };

function stKey(p) {
  if (p.sold) {
    return 'done';
  }
  if (p.status === 'ACTIVE') {
    return 'live';
  }
  if (p.status === 'REJECTED') {
    return 'reject';
  }
  return 'wait';
}
function countBy(key) {
  return items.value.filter((p) => stKey(p) === key).length;
}
const visible = computed(() =>
  activeFilter.value === 'all'
    ? items.value
    : items.value.filter((p) => stKey(p) === activeFilter.value)
);

function dealWord(t) {
  if (t === 'JEONSE') {
    return '전세';
  }
  if (t === 'MONTHLY_RENT') {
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
function listingTypeLabel(listingType) {
  return listingType === 'BY_OWNER'
    ? '집주인 직접'
    : listingType === 'BY_AGENT'
      ? '중개사 등록'
      : '-';
}
function formatDate(value) {
  return value ? String(value).slice(0, 10) : '-';
}

function actionsFor(st) {
  void st;
  return ['수정', '삭제'];
}
function btnClass(label) {
  return label === '삭제' ? 'danger' : '';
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

async function deleteProperty(p) {
  if (!confirm(`"${p.title}" 매물을 삭제하시겠습니까?`)) {
    return;
  }
  setBusy(p.id, true);
  message.value = '';
  try {
    await apiFetch(`/properties/${p.id}`, { method: 'DELETE' });
    items.value = items.value.filter((item) => item.id !== p.id);
    messageType.value = 'success';
    message.value = '매물을 삭제했습니다.';
  } catch (error) {
    messageType.value = 'error';
    message.value = error.message || '삭제에 실패했습니다.';
  } finally {
    setBusy(p.id, false);
  }
}

function onAction(label, p) {
  if (label === '수정') {
    router.push({ name: 'PropertyEdit', params: { id: p.id } });
    return;
  }
  if (label === '삭제') {
    deleteProperty(p);
    return;
  }
}

async function hydrate() {
  loading.value = true;
  try {
    items.value = await apiFetch('/properties/mine');
  } catch (error) {
    messageType.value = 'error';
    message.value = error.message || '매물을 불러오지 못했습니다.';
  } finally {
    loading.value = false;
  }
}

onMounted(() => {
  if (isAllowed.value) {
    hydrate();
  }
});
</script>
