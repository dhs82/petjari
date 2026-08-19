<template>
  <AppHeader />
  <RouterView />
  <AppFooter v-if="showFooter" />
  <FloatingWidget />
</template>

<script setup>
import { computed, onBeforeUnmount, watch } from 'vue';
import { useRoute } from 'vue-router';
import AppFooter from './components/AppFooter.vue';
import AppHeader from './components/AppHeader.vue';
import FloatingWidget from './components/FloatingWidget.vue';
import { auth } from './stores/auth';
import { notifications } from './stores/notifications';

const route = useRoute();

// 로그인(+memberId 확보) 시 실시간 알림 구독, 로그아웃 시 종료.
watch(
  () => auth.user?.memberId ?? null,
  (memberId) => {
    if (memberId !== null && memberId !== undefined) {
      notifications.init(memberId);
    } else {
      notifications.disconnect();
    }
  },
  { immediate: true }
);

// 홈(/): 다크 풀스크린 히어로 / 지도(/map): 풀뷰포트 app-page 셸 / 그 외: 흰 배경 sub-page
const isHome = computed(() => route.path === '/');
const isAppPage = computed(() => route.path === '/map');
const showFooter = computed(() => !isHome.value && !isAppPage.value);

watch(
  [isHome, isAppPage],
  ([home, app]) => {
    document.body.classList.toggle('sub-page', !home && !app);
    document.body.classList.toggle('app-page', app);
  },
  { immediate: true }
);

onBeforeUnmount(() => {
  document.body.classList.remove('sub-page', 'app-page');
});
</script>
