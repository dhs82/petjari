<template>
  <!-- ===== PAGE HERO ===== -->
  <section class="page-hero board-hero">
    <div class="page-hero-overlay"></div>
    <svg class="board-deco" viewBox="0 0 200 200" fill="none" aria-hidden="true">
      <circle cx="74" cy="74" r="26" stroke="rgba(255,255,255,0.2)" stroke-width="6" />
      <path
        d="M30 150c0-26 20-44 44-44s44 18 44 44"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="6"
        stroke-linecap="round"
      />
      <circle cx="140" cy="86" r="20" stroke="rgba(255,255,255,0.16)" stroke-width="6" />
      <path
        d="M112 150c0-22 14-38 34-38"
        stroke="rgba(255,255,255,0.16)"
        stroke-width="6"
        stroke-linecap="round"
      />
    </svg>
    <div class="page-hero-inner">
      <p class="page-hero-label">ADMIN</p>
      <h2 class="page-hero-title">회원 관리</h2>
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
        <span>관리자 페이지</span>
        <span class="bc-sep">›</span>
        <span class="bc-current">회원 관리</span>
      </div>
    </div>
  </section>

  <!-- ===== CONTENT ===== -->
  <main class="board">
    <div class="board-inner">
      <div v-if="!isAllowed" class="pp-card" role="status" aria-live="polite">
        <h3 class="pp-card-title">접근 권한이 없습니다.</h3>
        <p class="reg-access-note">{{ accessDeniedMessage }}</p>
      </div>

      <template v-else>
        <!-- 회원 유형 탭 (라우트 전환) -->
        <div class="press-tabs">
          <button
            type="button"
            class="tab"
            :class="{ 'is-active': mode === 'users' }"
            @click="goTab('/admin/users')"
          >
            반려인
          </button>
          <button
            type="button"
            class="tab"
            :class="{ 'is-active': mode === 'agents' }"
            @click="goTab('/admin/agents')"
          >
            중개사
          </button>
        </div>

        <p v-if="message" class="reg-access-note" role="alert" :style="{ color: messageColor }">
          {{ message }}
        </p>

        <!-- 요약 통계 -->
        <div class="adm-summary">
          <div class="adm-stat is-accent">
            <p class="s-k">{{ mode === 'agents' ? '전체 중개사' : '전체 회원' }}</p>
            <p class="s-v">{{ accounts.length }}<small>명</small></p>
          </div>
          <div v-for="stat in roleStats" :key="stat.value" class="adm-stat">
            <p class="s-k">{{ stat.label }}</p>
            <p class="s-v">{{ stat.count }}<small>명</small></p>
          </div>
        </div>

        <!-- 툴바: 건수 + 검색 -->
        <div class="board-toolbar">
          <p class="board-total">
            전체 <strong>{{ visibleAccounts.length }}</strong
            >명{{ loading ? ' · 불러오는 중…' : '' }}
          </p>
          <form class="press-search adm-search" @submit.prevent>
            <input
              v-model="keyword"
              type="text"
              class="search-input"
              placeholder="이름 또는 이메일 검색"
              aria-label="회원 검색"
            />
            <button class="search-btn" type="submit" aria-label="검색">
              <svg
                viewBox="0 0 24 24"
                width="18"
                height="18"
                fill="none"
                stroke="currentColor"
                stroke-width="2"
              >
                <circle cx="11" cy="11" r="7"></circle>
                <line x1="16.5" y1="16.5" x2="21" y2="21"></line>
              </svg>
            </button>
          </form>
        </div>

        <!-- 회원 테이블 -->
        <table class="board-table adm-table">
          <thead>
            <tr>
              <th>번호</th>
              <th>아이디</th>
              <th>이름</th>
              <th>이메일</th>
              <th>권한</th>
              <th>관리</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="!visibleAccounts.length">
              <td colspan="6" style="text-align: center; color: #aaa; padding: 40px">
                {{ loading ? '불러오는 중…' : '표시할 회원이 없습니다.' }}
              </td>
            </tr>
            <tr v-for="(account, index) in visibleAccounts" :key="account.memberId">
              <td class="col-no">{{ visibleAccounts.length - index }}</td>
              <td class="col-id">{{ account.username || account.email || account.memberId }}</td>
              <td>{{ account.name || '-' }}</td>
              <td>{{ account.email || '-' }}</td>
              <td>
                <select
                  v-if="mode === 'users'"
                  :value="drafts[account.memberId]?.role || account.role"
                  class="form-select"
                  :aria-label="`${account.name || account.email} 권한`"
                  @change="updateDraft({ memberId: account.memberId, role: $event.target.value })"
                >
                  <option v-for="opt in roleOptions" :key="opt.value" :value="opt.value">
                    {{ opt.label }}
                  </option>
                </select>
                <span v-else class="st st-ok">{{ roleLabel(account.role) }}</span>
              </td>
              <td>
                <span class="tbl-actions">
                  <button
                    v-if="mode === 'users'"
                    type="button"
                    class="tbl-btn primary"
                    :disabled="busyIds.has(account.memberId)"
                    @click="updateRole(account)"
                  >
                    권한 저장
                  </button>
                  <button
                    type="button"
                    class="tbl-btn danger"
                    :disabled="busyIds.has(account.memberId)"
                    @click="forceDelete(account)"
                  >
                    삭제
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
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { useRouter } from 'vue-router';
import { apiFetch, queryString } from '../api';
import { auth } from '../stores/auth';
import { isAdmin } from '../utils/auth-role';
import { USER_ROLE_OPTIONS } from '../utils/user-role';

const props = defineProps({
  mode: { type: String, default: 'users' },
});

const router = useRouter();
function goTab(path) {
  if (router.currentRoute.value.path !== path) {
    router.push(path);
  }
}

const accounts = ref([]);
const loading = ref(false);
const message = ref('');
const messageType = ref('error');
const keyword = ref('');
const drafts = reactive({});
const busyIds = ref(new Set());
const roleOptions = USER_ROLE_OPTIONS;
const isAllowed = computed(() => isAdmin(auth.user));
const mode = computed(() => props.mode);
const messageColor = computed(() => (messageType.value === 'success' ? '#2f6f4f' : '#c0392b'));

const accessDeniedMessage = computed(() =>
  props.mode === 'agents'
    ? '관리자 계정에서만 중개사별 매물 현황을 확인할 수 있습니다.'
    : '관리자 계정에서만 회원 권한과 강제 삭제를 처리할 수 있습니다.'
);

function roleLabel(role) {
  return roleOptions.find((opt) => opt.value === role)?.label || role;
}

const baseAccounts = computed(() =>
  mode.value === 'agents'
    ? accounts.value.filter((account) => account.role === 'AGENT')
    : accounts.value
);

const visibleAccounts = computed(() => {
  const kw = keyword.value.trim().toLowerCase();
  if (!kw) {
    return baseAccounts.value;
  }
  return baseAccounts.value.filter((account) =>
    [account.name, account.email, account.username]
      .filter(Boolean)
      .some((field) => field.toLowerCase().includes(kw))
  );
});

const roleStats = computed(() =>
  roleOptions.map((option) => ({
    ...option,
    count: accounts.value.filter((account) => account.role === option.value).length,
  }))
);

function resetDraft(account) {
  drafts[account.memberId] = { role: account.role };
}

function updateDraft({ memberId, role }) {
  if (!drafts[memberId]) {
    drafts[memberId] = { role };
    return;
  }
  drafts[memberId].role = role;
}

function setBusy(memberId, value) {
  const next = new Set(busyIds.value);
  if (value) {
    next.add(memberId);
  } else {
    next.delete(memberId);
  }
  busyIds.value = next;
}

async function loadAccounts() {
  loading.value = true;
  message.value = '';
  try {
    const role = mode.value === 'agents' ? 'AGENT' : '';
    accounts.value = await apiFetch(`/admin/users${queryString({ role })}`);
    accounts.value.forEach(resetDraft);
  } catch (error) {
    messageType.value = 'error';
    message.value = error.message;
  } finally {
    loading.value = false;
  }
}

async function updateRole(account) {
  setBusy(account.memberId, true);
  message.value = '';
  try {
    const draft = drafts[account.memberId];
    await apiFetch(`/admin/users/${account.memberId}/role`, {
      method: 'PUT',
      body: JSON.stringify(draft),
    });
    account.role = draft.role;
    messageType.value = 'success';
    message.value = '회원 권한을 변경했습니다.';
    resetDraft(account);
  } catch (error) {
    messageType.value = 'error';
    message.value = error.message;
  } finally {
    setBusy(account.memberId, false);
  }
}

async function forceDelete(account) {
  if (!confirm(`"${account.name || account.email}" 회원을 강제 삭제하시겠습니까?`)) {
    return;
  }
  setBusy(account.memberId, true);
  message.value = '';
  try {
    await apiFetch(`/admin/users/${account.memberId}`, { method: 'DELETE' });
    accounts.value = accounts.value.filter((item) => item.memberId !== account.memberId);
    delete drafts[account.memberId];
    messageType.value = 'success';
    message.value = '회원을 강제 삭제했습니다.';
  } catch (error) {
    messageType.value = 'error';
    message.value = error.message;
  } finally {
    setBusy(account.memberId, false);
  }
}

watch(mode, () => {
  keyword.value = '';
  if (isAllowed.value) {
    loadAccounts();
  }
});

onMounted(() => {
  if (isAllowed.value) {
    loadAccounts();
  }
});
</script>
