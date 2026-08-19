<template>
  <!-- 일반 회원 공개 가입 화면 -->
  <section class="page-hero board-hero">
    <div class="page-hero-overlay"></div>
    <div class="page-hero-inner">
      <p class="page-hero-label">NEW ACCOUNT</p>
      <h2 class="page-hero-title">회원가입</h2>
    </div>
  </section>

  <main class="board auth-board">
    <div class="auth-card auth-card--wide">
      <div class="auth-head">
        <p class="auth-sub">펫자리 계정을 만들고 우리 아이와 살 수 있는 집을 찾아보세요.</p>
      </div>

      <p
        v-if="message"
        class="auth-error"
        :class="{ 'auth-ok': messageType === 'success' }"
        role="alert"
      >
        {{ message }}
      </p>

      <form class="auth-form" novalidate @submit.prevent="submit">
        <div class="auth-grid">
          <div class="auth-field">
            <label class="pp-label" for="signup-email">이메일</label>
            <input
              id="signup-email"
              v-model.trim="form.email"
              type="email"
              class="form-input"
              autocomplete="email"
              required
            />
          </div>
          <div class="auth-field">
            <label class="pp-label" for="signup-name">이름</label>
            <input
              id="signup-name"
              v-model.trim="form.name"
              class="form-input"
              autocomplete="name"
              required
            />
          </div>
        </div>

        <div class="auth-grid">
          <div class="auth-field">
            <label class="pp-label" for="signup-password">비밀번호</label>
            <input
              id="signup-password"
              v-model="form.password"
              type="password"
              class="form-input"
              autocomplete="new-password"
              required
            />
            <span class="auth-hint">영문과 숫자를 포함해 8자 이상 입력하세요.</span>
          </div>
          <div class="auth-field">
            <label class="pp-label" for="signup-phone">전화번호</label>
            <input
              id="signup-phone"
              v-model.trim="form.phone"
              type="tel"
              inputmode="tel"
              class="form-input"
              autocomplete="tel"
              placeholder="010-1234-5678"
              required
            />
            <span class="auth-hint">하이픈 없이 입력해도 됩니다. (예: 01012345678)</span>
          </div>
        </div>

        <p class="auth-hint auth-role-notice">
          공개 가입은 일반 회원으로 생성됩니다. 중개사 권한은 관리자 확인 후 별도로 부여됩니다.
        </p>

        <button type="submit" class="btn-submit auth-submit" :disabled="isSubmitting">
          {{ isSubmitting ? '등록 중' : '계정 만들기' }}
        </button>

        <p class="auth-secondary">
          이미 계정이 있나요? <RouterLink to="/login">로그인</RouterLink>
        </p>
      </form>
    </div>
  </main>
</template>

<script setup>
import { reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { apiFetch } from '../api';

const router = useRouter();
const form = reactive({
  email: '',
  password: '',
  name: '',
  phone: '',
});
const message = ref('');
const messageType = ref('error');
const isSubmitting = ref(false);

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PASSWORD_PATTERN = /^(?=.*[a-zA-Z])(?=.*\d).{8,}$/;
const PHONE_PATTERN = /^01[016789]-?\d{3,4}-?\d{4}$/;

function validate() {
  if (!EMAIL_PATTERN.test(form.email)) {
    return '올바른 이메일 형식을 입력해주세요.';
  }
  if (!PASSWORD_PATTERN.test(form.password)) {
    return '비밀번호는 영문과 숫자를 조합해 8자 이상이어야 합니다.';
  }
  if (!form.name.trim()) {
    return '이름을 입력해주세요.';
  }
  if (form.name.length > 50) {
    return '이름은 50자 이내로 입력해주세요.';
  }
  if (!PHONE_PATTERN.test(form.phone)) {
    return '올바른 휴대폰 번호를 입력해주세요. (예: 010-1234-5678)';
  }
  return '';
}

async function submit() {
  message.value = '';
  const validationError = validate();
  if (validationError) {
    messageType.value = 'error';
    message.value = validationError;
    return;
  }
  isSubmitting.value = true;
  try {
    await apiFetch('/auth/signup', {
      method: 'POST',
      body: JSON.stringify({ ...form, role: 'USER' }),
    });
    router.push('/login');
  } catch (error) {
    messageType.value = 'error';
    message.value = error.message;
  } finally {
    isSubmitting.value = false;
  }
}
</script>

<style scoped>
.auth-board {
  display: flex;
  justify-content: center;
  align-items: flex-start;
}
.auth-card {
  width: 100%;
  max-width: 440px;
  margin: 20px auto;
  padding: 40px 36px;
  background: #fff;
  border: 1px solid #e7e7e7;
  border-radius: 14px;
  box-shadow: 0 18px 48px rgba(31, 45, 61, 0.06);
}
.auth-card--wide {
  max-width: 620px;
}
.auth-head {
  margin-bottom: 28px;
  text-align: center;
}
.auth-eyebrow {
  font-family: 'Montserrat', sans-serif;
  font-weight: 700;
  font-size: 12px;
  letter-spacing: 2px;
  color: #2f7d5c;
}
.auth-title {
  margin-top: 8px;
  font-size: 28px;
  font-weight: 700;
  color: #1a1a1a;
}
.auth-sub {
  margin-top: 10px;
  font-size: 14px;
  color: #777;
  line-height: 1.6;
}
.auth-form {
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.auth-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
}
.auth-field {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.auth-hint {
  font-size: 12px;
  color: #999;
}
.auth-submit {
  width: 100%;
  margin-top: 4px;
}
.auth-error {
  margin-bottom: 18px;
  padding: 12px 14px;
  border-radius: 8px;
  background: #fdecec;
  color: #c0392b;
  font-size: 14px;
}
.auth-ok {
  background: #e7f5ee;
  color: #226847;
}
.auth-secondary {
  text-align: center;
  font-size: 14px;
  color: #666;
}
.auth-secondary a {
  color: #2f7d5c;
}
.auth-secondary a:hover {
  text-decoration: underline;
}
@media (max-width: 560px) {
  .auth-grid {
    grid-template-columns: 1fr;
  }
}
</style>
