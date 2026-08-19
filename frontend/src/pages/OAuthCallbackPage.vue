<template>
  <main class="board auth-board">
    <div class="auth-card">
      <p v-if="errorMessage" class="auth-error" role="alert">{{ errorMessage }}</p>
      <p v-else class="auth-sub" role="status" aria-live="polite">{{ statusMessage }}</p>
    </div>
  </main>
</template>

<script setup>
import { onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { setAuthToken } from '../api';
import { auth } from '../stores/auth';

const route = useRoute();
const router = useRouter();
const statusMessage = ref('카카오 로그인을 완료하고 있습니다.');
const errorMessage = ref('');

onMounted(async () => {
  const fragment = new URLSearchParams(String(route.hash || '').replace(/^#/, ''));
  const error = fragment.get('error') || '';
  window.history.replaceState({}, document.title, route.path || '/oauth/callback');
  if (error) {
    errorMessage.value = error;
    return;
  }

  const accessToken = fragment.get('accessToken') || '';
  if (!accessToken) {
    errorMessage.value = '카카오 로그인 토큰을 확인할 수 없습니다.';
    return;
  }

  try {
    setAuthToken(accessToken);
    await auth.refresh();
    router.replace(safeRedirect(fragment.get('redirect') || ''));
  } catch (caughtError) {
    errorMessage.value = caughtError.message || '카카오 로그인 처리에 실패했습니다.';
  }
});

function safeRedirect(value) {
  if (!value || !value.startsWith('/') || value.startsWith('//')) {
    return '/';
  }
  return value;
}
</script>
