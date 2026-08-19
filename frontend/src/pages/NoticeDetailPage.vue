<template>
  <!-- ===== PAGE HERO ===== -->
  <section class="page-hero board-hero">
    <div class="page-hero-overlay"></div>
    <svg class="board-deco" viewBox="0 0 200 200" fill="none" aria-hidden="true">
      <path
        d="M30 40h120a16 16 0 0 1 16 16v66a16 16 0 0 1-16 16H78l-30 28v-28H30a16 16 0 0 1-16-16V56a16 16 0 0 1 16-16Z"
        stroke="rgba(255,255,255,0.18)"
        stroke-width="6"
      />
      <line
        x1="44"
        y1="74"
        x2="136"
        y2="74"
        stroke="rgba(255,255,255,0.18)"
        stroke-width="6"
        stroke-linecap="round"
      />
      <line
        x1="44"
        y1="100"
        x2="110"
        y2="100"
        stroke="rgba(255,255,255,0.18)"
        stroke-width="6"
        stroke-linecap="round"
      />
    </svg>
    <div class="page-hero-inner">
      <p class="page-hero-label">COMMUNITY</p>
      <h2 class="page-hero-title">게시판</h2>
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
        <span>커뮤니티</span>
        <span class="bc-sep">›</span>
        <RouterLink to="/notices" class="bc-link">게시판</RouterLink>
        <span class="bc-sep">›</span>
        <span class="bc-current">게시글</span>
      </div>
    </div>
  </section>

  <!-- ===== CONTENT ===== -->
  <main class="board">
    <div class="write-inner">
      <p v-if="message" class="reg-access-note" role="alert" style="color: #c0392b">
        {{ message }}
      </p>

      <article v-if="notice" class="pp-card view-post">
        <header class="view-head">
          <h1 class="view-title">{{ notice.title }}</h1>
          <p class="view-meta">
            <span>작성자 {{ notice.writer || '운영자' }}</span>
            <span>등록일 {{ notice.date }}</span>
            <span>조회 {{ notice.views }}</span>
          </p>
        </header>
        <div class="view-body" style="white-space: pre-wrap">{{ notice.content }}</div>
        <footer class="write-actions">
          <RouterLink to="/notices" class="btn-cancel">목록</RouterLink>
          <div v-if="canManageNotice" class="write-actions-right">
            <RouterLink :to="`/notices/${notice.id}/edit`" class="btn-temp">수정</RouterLink>
            <button type="button" class="btn-submit" @click="deleteNotice">삭제</button>
          </div>
        </footer>
      </article>
    </div>
  </main>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { apiFetch } from '../api';
import { auth } from '../stores/auth';
import { isAdmin } from '../utils/auth-role';

const route = useRoute();
const router = useRouter();
const notice = ref(null);
const message = ref('');
const canManageNotice = computed(() => auth.isAuthenticated && isAdmin(auth.user));

async function loadNotice() {
  try {
    notice.value = await apiFetch(`/notices/${route.params.id}`);
  } catch (error) {
    message.value = error.message;
  }
}

async function deleteNotice() {
  if (!confirm('정말 삭제하시겠습니까?')) {
    return;
  }
  await apiFetch(`/notices/${route.params.id}`, { method: 'DELETE' });
  router.push('/notices');
}

onMounted(loadNotice);
</script>

<style scoped>
.view-post {
  display: flex;
  flex-direction: column;
  gap: 24px;
}
.view-head {
  border-bottom: 1px solid #e7e7e7;
  padding-bottom: 18px;
}
.view-title {
  font-size: 24px;
  font-weight: 700;
  color: #1a1a1a;
  line-height: 1.4;
}
.view-meta {
  margin-top: 12px;
  display: flex;
  gap: 18px;
  font-size: 13px;
  color: #888;
}
.view-body {
  font-size: 15px;
  line-height: 1.9;
  color: #333;
  min-height: 160px;
}
</style>
