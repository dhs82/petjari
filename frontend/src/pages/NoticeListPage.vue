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
        <span class="bc-current">게시판</span>
      </div>
    </div>
  </section>

  <!-- ===== CONTENT ===== -->
  <main class="board">
    <div class="board-inner">
      <!-- Section heading -->
      <div class="section-head">
        <p class="section-head-light">이웃과 함께 나누는</p>
        <p class="section-head-bold">부동산 이야기</p>
      </div>

      <!-- Category tabs (분류 메타 미보유 — 시각 탭) -->
      <div class="board-cats">
        <button
          v-for="cat in categories"
          :key="cat"
          class="cat"
          :class="{ 'is-active': activeCat === cat }"
          @click="activeCat = cat"
        >
          {{ cat }}
        </button>
      </div>

      <!-- Toolbar : total count + write button -->
      <div class="board-toolbar">
        <p class="board-total">
          {{ activeCat }} <strong>{{ filteredNotices.length }}</strong
          >건
        </p>
        <RouterLink v-if="canManageNotices" to="/notices/new" class="btn-write">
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
          글쓰기
        </RouterLink>
      </div>

      <!-- List table -->
      <table class="board-table">
        <colgroup>
          <col style="width: 80px" />
          <col style="width: 90px" />
          <col />
          <col style="width: 120px" />
          <col style="width: 120px" />
          <col style="width: 80px" />
        </colgroup>
        <thead>
          <tr>
            <th>번호</th>
            <th>분류</th>
            <th>제목</th>
            <th>작성자</th>
            <th>등록일</th>
            <th>조회</th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="!filteredNotices.length">
            <td
              colspan="6"
              class="col-title"
              style="text-align: center; color: #aaa; padding: 40px"
            >
              게시글이 없습니다.
            </td>
          </tr>
          <tr v-for="(notice, index) in filteredNotices" :key="notice.id">
            <td class="col-no">{{ filteredNotices.length - index }}</td>
            <td class="col-cat">{{ notice.category || '안내' }}</td>
            <td class="col-title">
              <RouterLink :to="`/notices/${notice.id}`">{{ notice.title }}</RouterLink>
            </td>
            <td class="col-writer">{{ notice.writer || '운영자' }}</td>
            <td class="col-date">{{ notice.date }}</td>
            <td class="col-view">{{ notice.views }}</td>
          </tr>
        </tbody>
      </table>

      <!-- Search -->
      <form class="press-search" @submit.prevent="loadNotices">
        <select v-model="searchScope" class="search-select" aria-label="검색 범위">
          <option>제목</option>
          <option>제목+내용</option>
          <option>작성자</option>
        </select>
        <input
          v-model="keyword"
          type="text"
          class="search-input"
          placeholder="검색어를 입력하세요"
          aria-label="게시판 검색어"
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
  </main>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue';
import { apiFetch, queryString } from '../api';
import { auth } from '../stores/auth';
import { isAdmin } from '../utils/auth-role';

const categories = ['전체', '공지', '자유', '질문', '정보·팁'];
const activeCat = ref('전체');
const searchScope = ref('제목');
const keyword = ref('');
const notices = ref([]);
const canManageNotices = computed(() => auth.isAuthenticated && isAdmin(auth.user));

// 분류 탭으로 필터링 — '전체'면 전부, 그 외엔 category 일치만
const filteredNotices = computed(() =>
  activeCat.value === '전체'
    ? notices.value
    : notices.value.filter((notice) => (notice.category || '') === activeCat.value)
);

async function loadNotices() {
  notices.value = await apiFetch(`/notices${queryString({ keyword: keyword.value })}`);
}

onMounted(loadNotices);
</script>
