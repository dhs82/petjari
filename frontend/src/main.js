import { createApp } from 'vue';
import App from './App.vue';
import router from './router';
import { auth } from './stores/auth';
// 공통 레이아웃과 페이지 토큰은 전역 스타일로 공유한다.
import './assets/styles.css';

auth.refresh().finally(() => {
  createApp(App).use(router).mount('#app');
});
