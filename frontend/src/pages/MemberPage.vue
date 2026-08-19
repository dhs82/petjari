<template>
  <!-- 회원 정보와 반려동물 프로필 관리 -->
  <section class="page-hero board-hero">
    <div class="page-hero-overlay"></div>
    <svg class="board-deco" viewBox="0 0 200 200" fill="none" aria-hidden="true">
      <circle cx="100" cy="78" r="30" stroke="rgba(255,255,255,0.2)" stroke-width="6" />
      <path
        d="M44 160c0-31 25-52 56-52s56 21 56 52"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="6"
        stroke-linecap="round"
      />
    </svg>
    <div class="page-hero-inner">
      <p class="page-hero-label">MYPAGE</p>
      <h2 class="page-hero-title">회원정보 수정</h2>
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
        <span class="bc-current">회원정보 수정</span>
      </div>
    </div>
  </section>

  <main class="board">
    <div class="myedit">
      <form class="reg-form" @submit.prevent="save">
        <!-- 프로필 -->
        <section class="reg-section">
          <div class="me-profile">
            <div class="me-avatar">{{ avatarChar }}</div>
            <div class="me-profile-info">
              <p class="me-profile-name">
                {{ member.name || '회원' }}
                <span class="me-role">{{ roleLabel(member.role) }}</span>
              </p>
              <p class="me-profile-email">
                {{ member.email
                }}<template v-if="member.status"> · {{ statusLabel(member.status) }}</template>
              </p>
            </div>
          </div>
        </section>

        <p v-if="message" class="reg-access-note" role="alert" :style="{ color: messageColor }">
          {{ message }}
        </p>

        <!-- 기본 정보 -->
        <section class="reg-section">
          <h3 class="reg-sec-title">기본 정보</h3>
          <div class="reg-grid">
            <div class="reg-field">
              <label class="pp-label" for="me-name">이름</label>
              <input id="me-name" v-model="form.name" type="text" class="form-input" />
            </div>
            <div class="reg-field">
              <label class="pp-label" for="me-phone">연락처</label>
              <input id="me-phone" v-model="form.phone" type="tel" class="form-input" />
            </div>
          </div>
          <div class="reg-field">
            <label class="pp-label" for="me-email"
              >이메일 <span class="me-fixed">변경 불가</span></label
            >
            <input id="me-email" :value="member.email" type="email" class="form-input" readonly />
          </div>
        </section>

        <!-- 비밀번호 변경 -->
        <section class="reg-section">
          <h3 class="reg-sec-title">비밀번호 변경</h3>
          <div class="reg-field">
            <label class="pp-label" for="me-pw0">현재 비밀번호</label>
            <input
              id="me-pw0"
              v-model="form.currentPassword"
              type="password"
              class="form-input"
              placeholder="비밀번호를 바꿀 때만 입력"
            />
          </div>
          <div class="reg-grid">
            <div class="reg-field">
              <label class="pp-label" for="me-pw1">새 비밀번호</label>
              <input
                id="me-pw1"
                v-model="form.newPassword"
                type="password"
                class="form-input"
                placeholder="8자 이상, 영문·숫자 조합"
              />
            </div>
            <div class="reg-field">
              <label class="pp-label" for="me-pw2">새 비밀번호 확인</label>
              <input
                id="me-pw2"
                v-model="form.confirmPassword"
                type="password"
                class="form-input"
                placeholder="다시 입력"
              />
              <p class="me-pw-hint" :class="pwHintClass">{{ pwHint }}</p>
            </div>
          </div>
        </section>

        <!-- 반려동물 프로필 -->
        <section class="reg-section">
          <h3 class="reg-sec-title">
            반려동물 프로필 <span class="reg-auto reg-auto--data">맞춤 추천 반영</span>
          </h3>
          <p class="reg-access-note">
            함께 사는 반려동물의 생활 특성을 저장하면 <strong>맞춤 매물 추천</strong>과
            <strong>펫자리 적합도</strong> 계산에 반영됩니다.
          </p>
          <div class="reg-grid">
            <div class="reg-field">
              <label class="pp-label" for="pet-primary-type">함께 사는 동물</label>
              <select
                id="pet-primary-type"
                v-model="petProfile.primaryPetType"
                class="form-select pp-full"
              >
                <option value="">선택하세요</option>
                <option v-for="option in petTypeOptions" :key="option.value" :value="option.value">
                  {{ option.label }}
                </option>
              </select>
            </div>
            <div class="reg-field">
              <label class="pp-label" for="pet-size">크기</label>
              <select id="pet-size" v-model="petProfile.petSize" class="form-select pp-full">
                <option value="">선택하세요</option>
                <option v-for="option in petSizeOptions" :key="option.value" :value="option.value">
                  {{ option.label }}
                </option>
              </select>
            </div>
          </div>
          <div class="reg-field">
            <label class="pp-label" for="pet-count">마릿수</label>
            <input
              id="pet-count"
              v-model.number="petProfile.petCount"
              type="number"
              min="1"
              max="20"
              class="form-input"
            />
          </div>
          <fieldset class="me-pet-needs">
            <legend class="pp-label">집을 고를 때 필요한 조건</legend>
            <div class="me-noti">
              <label class="chk">
                <input v-model="petProfile.hasMobilityNeeds" type="checkbox" />
                <span>관절·이동 배려가 필요해요</span>
              </label>
              <label class="chk">
                <input v-model="petProfile.needsQuietHome" type="checkbox" />
                <span>조용한 주거 환경이 중요해요</span>
              </label>
              <label class="chk">
                <input v-model="petProfile.needsNearbyVet" type="checkbox" />
                <span>가까운 동물병원이 필요해요</span>
              </label>
              <label class="chk">
                <input v-model="petProfile.needsWalkingSpace" type="checkbox" />
                <span>산책 공간이 중요해요</span>
              </label>
            </div>
          </fieldset>
          <div class="reg-field">
            <label class="pp-label" for="pet-profile-note">추가 메모</label>
            <textarea
              id="pet-profile-note"
              v-model="petProfile.note"
              class="reg-textarea"
              maxlength="500"
              placeholder="예: 슬개골 관리 중이라 계단이 적은 집을 선호해요."
            ></textarea>
          </div>
          <p
            v-if="petProfileMessage"
            class="reg-access-note"
            role="status"
            :style="{ color: petProfileMessageColor }"
          >
            {{ petProfileMessage }}
          </p>
          <div class="write-actions write-actions--inline">
            <button
              type="button"
              class="btn-line"
              :disabled="petProfileSaving || petProfileLoading"
              @click="savePetProfile"
            >
              {{ petProfileSaving ? '저장 중…' : '반려동물 프로필 저장' }}
            </button>
          </div>
        </section>

        <!-- actions -->
        <div class="write-actions">
          <RouterLink to="/" class="btn-cancel">취소</RouterLink>
          <button type="submit" class="btn-submit" :disabled="isSaving">
            {{ isSaving ? '저장 중…' : '변경사항 저장' }}
          </button>
        </div>

        <p class="me-withdraw">
          <button type="button" class="me-withdraw-button" @click="withdraw">회원 탈퇴</button>
        </p>
      </form>
    </div>
  </main>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { apiFetch } from '../api';
import { auth } from '../stores/auth';

const router = useRouter();
const member = reactive({ email: '', name: '', phone: '', role: 'USER', status: 'ACTIVE' });
const form = reactive({
  name: '',
  phone: '',
  currentPassword: '',
  newPassword: '',
  confirmPassword: '',
});
const message = ref('');
const messageType = ref('error');
const isSaving = ref(false);
const messageColor = computed(() => (messageType.value === 'success' ? '#2f6f4f' : '#c0392b'));

const avatarChar = computed(() => (member.name || member.email || 'M').slice(0, 1));

const ROLE_LABELS = { USER: '반려인', AGENT: '중개사', ADMIN: '관리자' };
const STATUS_LABELS = { ACTIVE: '활성', SUSPENDED: '정지', WITHDRAWN: '탈퇴' };
function roleLabel(role) {
  return ROLE_LABELS[role] || role || '-';
}
function statusLabel(status) {
  return STATUS_LABELS[status] || status || '';
}

const pwHint = computed(() => {
  if (!form.confirmPassword) {
    return '';
  }
  return form.newPassword === form.confirmPassword
    ? '비밀번호가 일치합니다 ✓'
    : '비밀번호가 일치하지 않습니다';
});
const pwHintClass = computed(() => {
  if (!form.confirmPassword) {
    return '';
  }
  return form.newPassword === form.confirmPassword ? 'ok' : 'no';
});

const petTypeOptions = [
  { value: 'DOG', label: '강아지' },
  { value: 'CAT', label: '고양이' },
  { value: 'BOTH', label: '강아지와 고양이' },
  { value: 'OTHER', label: '그 외 반려동물' },
];
const petSizeOptions = [
  { value: 'SMALL', label: '소형' },
  { value: 'MEDIUM', label: '중형' },
  { value: 'LARGE', label: '대형' },
  { value: 'MIXED', label: '여러 크기' },
];
const petProfile = reactive({
  primaryPetType: '',
  petSize: '',
  petCount: 1,
  hasMobilityNeeds: false,
  needsQuietHome: false,
  needsNearbyVet: false,
  needsWalkingSpace: false,
  note: '',
});
const petProfileLoading = ref(false);
const petProfileSaving = ref(false);
const petProfileMessage = ref('');
const petProfileMessageType = ref('success');
const petProfileMessageColor = computed(() =>
  petProfileMessageType.value === 'success' ? '#146c5b' : '#c0392b'
);
async function loadPetProfile() {
  petProfileLoading.value = true;
  try {
    const payload = await apiFetch('/me/pet-profile');
    Object.assign(petProfile, {
      ...payload,
      primaryPetType: payload.primaryPetType || '',
      petSize: payload.petSize || '',
      petCount: payload.petCount || 1,
      note: payload.note || '',
    });
  } catch (error) {
    petProfileMessageType.value = 'error';
    petProfileMessage.value = error.message || '반려동물 프로필을 불러오지 못했습니다.';
  } finally {
    petProfileLoading.value = false;
  }
}

async function savePetProfile() {
  petProfileMessage.value = '';
  if (!petProfile.primaryPetType || !petProfile.petSize) {
    petProfileMessageType.value = 'error';
    petProfileMessage.value = '함께 사는 동물과 크기를 선택해주세요.';
    return;
  }
  if (petProfile.petCount < 1 || petProfile.petCount > 20) {
    petProfileMessageType.value = 'error';
    petProfileMessage.value = '마릿수는 1~20 사이로 입력해주세요.';
    return;
  }
  if ((petProfile.note || '').trim().length > 500) {
    petProfileMessageType.value = 'error';
    petProfileMessage.value = '반려동물 프로필 메모는 500자 이내로 입력해주세요.';
    return;
  }
  petProfileSaving.value = true;
  try {
    const payload = await apiFetch('/me/pet-profile', {
      method: 'PUT',
      body: JSON.stringify(petProfile),
    });
    Object.assign(petProfile, payload);
    petProfileMessageType.value = 'success';
    petProfileMessage.value = '반려동물 프로필을 저장했습니다.';
  } catch (error) {
    petProfileMessageType.value = 'error';
    petProfileMessage.value = error.message || '반려동물 프로필을 저장하지 못했습니다.';
  } finally {
    petProfileSaving.value = false;
  }
}

async function loadMember() {
  try {
    const payload = await apiFetch('/member');
    Object.assign(member, payload);
    form.name = payload.name || '';
    form.phone = payload.phone || '';
  } catch (error) {
    messageType.value = 'error';
    message.value = error.message || '회원 정보를 불러오지 못했습니다.';
  }
}

const PHONE_PATTERN = /^01[016789]-?\d{3,4}-?\d{4}$/;
const PASSWORD_PATTERN = /^(?=.*[a-zA-Z])(?=.*\d).{8,}$/;

async function save() {
  message.value = '';
  if (!form.name.trim() || !form.phone.trim()) {
    messageType.value = 'error';
    message.value = '이름과 전화번호를 입력해주세요.';
    return;
  }
  if (form.name.trim().length > 50) {
    messageType.value = 'error';
    message.value = '이름은 50자 이내로 입력해주세요.';
    return;
  }
  if (!PHONE_PATTERN.test(form.phone.trim())) {
    messageType.value = 'error';
    message.value = '올바른 휴대폰 번호를 입력해주세요. (예: 010-1234-5678)';
    return;
  }
  if (form.newPassword) {
    if (!form.currentPassword) {
      messageType.value = 'error';
      message.value = '현재 비밀번호를 입력해주세요.';
      return;
    }
    if (!PASSWORD_PATTERN.test(form.newPassword)) {
      messageType.value = 'error';
      message.value = '새 비밀번호는 영문과 숫자를 조합해 8자 이상이어야 합니다.';
      return;
    }
  }
  if (form.confirmPassword && form.newPassword !== form.confirmPassword) {
    messageType.value = 'error';
    message.value = '새 비밀번호와 확인 값이 일치하지 않습니다.';
    return;
  }
  isSaving.value = true;
  try {
    const payload = await apiFetch('/member', {
      method: 'PUT',
      body: JSON.stringify({
        name: form.name,
        phone: form.phone,
        currentPassword: form.currentPassword,
        newPassword: form.newPassword,
      }),
    });
    Object.assign(member, payload.member);
    if (payload.user) {
      auth.setUser(payload.user);
    }
    form.currentPassword = '';
    form.newPassword = '';
    form.confirmPassword = '';
    messageType.value = 'success';
    message.value = payload.message || '회원 정보를 저장했습니다.';
  } catch (error) {
    messageType.value = 'error';
    message.value = error.message || '저장에 실패했습니다.';
  } finally {
    isSaving.value = false;
  }
}

async function withdraw() {
  if (!confirm('정말 탈퇴하시겠습니까? 되돌릴 수 없습니다.')) {
    return;
  }
  try {
    await apiFetch('/member', { method: 'DELETE' });
    auth.setUser(null);
    router.push('/');
  } catch (error) {
    messageType.value = 'error';
    message.value = error.message || '탈퇴에 실패했습니다.';
  }
}

onMounted(() => {
  loadMember();
  loadPetProfile();
});
</script>

<style scoped>
.me-pet-needs {
  margin: 1rem 0;
  padding: 0;
  border: 0;
}

.write-actions--inline {
  justify-content: flex-start;
  margin-top: 1rem;
}

.me-withdraw-button {
  border: 0;
  padding: 2px;
  background: none;
  font: inherit;
  font-size: 13px;
  color: #777;
  text-decoration: underline;
  cursor: pointer;
}

.me-withdraw-button:hover,
.me-withdraw-button:focus-visible {
  color: #b83224;
}
</style>
