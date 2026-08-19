<template>
  <main class="error-page">
    <section class="error-card" role="alert" aria-labelledby="error-title">
      <p class="error-code" aria-hidden="true">{{ display.code }}</p>
      <h1 id="error-title" class="error-title">{{ display.title }}</h1>
      <p class="error-message">{{ display.message }}</p>

      <div class="error-actions">
        <RouterLink to="/" class="error-btn error-btn--primary"> 홈으로 가기 </RouterLink>
        <button type="button" class="error-btn error-btn--ghost" @click="goBack">
          이전 페이지
        </button>
      </div>
    </section>
  </main>
</template>

<script setup>
import { computed } from 'vue';
import { useRoute, useRouter } from 'vue-router';

const props = defineProps({
  code: { type: [String, Number], default: null },
  title: { type: String, default: null },
  message: { type: String, default: null },
});

const route = useRoute();
const router = useRouter();

// 코드별 기본 안내 문구. 명시 props > 라우트 query > 404 기본.
const PRESETS = {
  403: {
    title: '접근 권한이 없습니다',
    message: '요청하신 페이지에 접근할 권한이 없습니다. 로그인 상태나 권한을 확인해주세요.',
  },
  404: {
    title: '페이지를 찾을 수 없습니다',
    message: '요청하신 페이지가 존재하지 않거나 주소가 변경되었습니다. 주소를 다시 확인해주세요.',
  },
  500: {
    title: '서버 오류가 발생했습니다',
    message: '일시적인 서버 오류로 요청을 처리하지 못했습니다. 잠시 후 다시 시도해주세요.',
  },
};

const display = computed(() => {
  const code = String(props.code ?? route.query.code ?? '404');
  const preset = PRESETS[code] ?? PRESETS['404'];
  return {
    code,
    title: props.title ?? route.query.title ?? preset.title,
    message: props.message ?? route.query.message ?? preset.message,
  };
});

function goBack() {
  if (globalThis.history.length > 1) {
    router.back();
  } else {
    router.push('/');
  }
}
</script>

<style scoped>
.error-page {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 70vh;
  padding: 3rem 1.25rem;
}

.error-card {
  width: 100%;
  max-width: 520px;
  text-align: center;
  padding: 2.5rem 2rem;
  border: 1px solid rgba(33, 60, 51, 0.12);
  border-radius: 18px;
  background: #fff;
  box-shadow: 0 18px 48px rgba(31, 45, 61, 0.08);
}

.error-code {
  margin: 0;
  font-size: 4rem;
  font-weight: 800;
  line-height: 1;
  color: #2f7d5c;
  letter-spacing: 0.04em;
}

.error-title {
  margin: 0.75rem 0 0;
  font-size: 1.4rem;
  font-weight: 700;
  color: #213c33;
}

.error-message {
  margin: 0.75rem auto 0;
  max-width: 40ch;
  color: #5a6a63;
  line-height: 1.6;
}

.error-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 0.75rem;
  justify-content: center;
  margin-top: 1.75rem;
}

.error-btn {
  appearance: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0.7rem 1.4rem;
  font-size: 0.95rem;
  font-weight: 600;
  border-radius: 10px;
  cursor: pointer;
  text-decoration: none;
  border: 1px solid transparent;
}

.error-btn--primary {
  background: #2f7d5c;
  color: #fff;
}

.error-btn--primary:hover {
  background: #163f80;
}

.error-btn--ghost {
  background: #fff;
  color: #213c33;
  border-color: rgba(33, 60, 51, 0.2);
}

.error-btn--ghost:hover {
  background: rgba(33, 60, 51, 0.05);
}

.error-btn:focus-visible {
  outline: 2px solid #2f7d5c;
  outline-offset: 2px;
}
</style>
