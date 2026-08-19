<template>
  <!-- 로그인 화면 -->
  <!-- page-hero: 고정 헤더(흰 글자)가 어두운 띠 위에 보이도록 + 상단 여백 확보 -->
  <section class="page-hero board-hero">
    <div class="page-hero-overlay"></div>
    <div class="page-hero-inner">
      <p class="page-hero-label">PETJARI ACCOUNT</p>
      <h2 class="page-hero-title">로그인</h2>
    </div>
  </section>

  <main class="board auth-board">
    <div class="auth-card">
      <div class="auth-head">
        <p class="auth-sub">반려동물 프로필과 관심 매물, 중개 제안을 한곳에서 관리하세요.</p>
      </div>

      <p v-if="errorMessage" class="auth-error" role="alert">{{ errorMessage }}</p>

      <form class="auth-form" novalidate @submit.prevent="submit">
        <div class="auth-field">
          <label class="pp-label" for="login-email">이메일</label>
          <input
            id="login-email"
            v-model.trim="form.email"
            type="text"
            class="form-input"
            autocomplete="username"
            required
          />
        </div>
        <div class="auth-field">
          <label class="pp-label" for="login-password">비밀번호</label>
          <input
            id="login-password"
            v-model="form.password"
            type="password"
            class="form-input"
            autocomplete="current-password"
            required
          />
        </div>

        <button type="submit" class="btn-submit auth-submit" :disabled="isSubmitting">
          {{ isSubmitting ? '확인 중' : '로그인' }}
        </button>

        <button type="button" class="kakao-login-btn" @click="loginWithKakao">
          카카오로 로그인
        </button>

        <div class="auth-links">
          <RouterLink to="/signup">회원가입</RouterLink>
          <RouterLink to="/find-password">비밀번호 찾기</RouterLink>
        </div>
      </form>
    </div>
  </main>
</template>

<script setup>
import { reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { kakaoAuthorizeUrl } from '../api';
import { auth } from '../stores/auth';

const router = useRouter();
const route = useRoute();
const form = reactive({ email: '', password: '' });
const errorMessage = ref('');
const isSubmitting = ref(false);

async function submit() {
  errorMessage.value = '';
  if (!form.email.trim() || !form.password) {
    errorMessage.value = '이메일과 비밀번호를 입력해주세요.';
    return;
  }
  isSubmitting.value = true;
  try {
    await auth.login(form);
    router.push(route.query.redirect || '/');
  } catch (error) {
    errorMessage.value = error.message;
  } finally {
    isSubmitting.value = false;
  }
}

function loginWithKakao() {
  const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '';
  window.location.href = kakaoAuthorizeUrl(redirect);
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
.auth-field {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.auth-submit {
  width: 100%;
  margin-top: 4px;
}
.kakao-login-btn {
  width: 100%;
  min-height: 48px;
  border: 1px solid #fee500;
  border-radius: 8px;
  background: #fee500;
  color: #191600;
  font-size: 15px;
  font-weight: 700;
}
.kakao-login-btn:hover {
  background: #f4dc00;
}
.auth-error {
  margin-bottom: 18px;
  padding: 12px 14px;
  border-radius: 8px;
  background: #fdecec;
  color: #c0392b;
  font-size: 14px;
}
.auth-links {
  display: flex;
  justify-content: center;
  gap: 18px;
  font-size: 14px;
  color: #2f7d5c;
}
.auth-links a:hover {
  text-decoration: underline;
}
</style>
