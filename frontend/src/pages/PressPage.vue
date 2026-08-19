<template>
  <!-- ===== PAGE HERO ===== -->
  <section
    class="page-hero"
    style="
      background-image: url('https://images.unsplash.com/photo-1611162617213-7d7a39e9b1d7?q=80&w=2074&auto=format&fit=crop');
    "
  >
    <div class="page-hero-overlay"></div>
    <div class="page-hero-inner">
      <p class="page-hero-label">MEDIA</p>
      <h2 class="page-hero-title">반려생활 주거 뉴스</h2>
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
        <span>MEDIA</span>
        <span class="bc-sep">›</span>
        <span class="bc-current">반려생활 주거 뉴스</span>
      </div>
    </div>
  </section>

  <!-- ===== CONTENT ===== -->
  <main class="press">
    <div class="press-inner">
      <!-- List (실제 /news 연동: 제목·언론사·원문 링크. 썸네일은 장식) -->
      <p v-if="errorMessage" class="press-desc" role="alert">{{ errorMessage }}</p>
      <p
        v-else-if="loading"
        class="press-loading"
        role="status"
        aria-live="polite"
        aria-atomic="true"
      >
        뉴스를 가져오는 중입니다. {{ newsLoadCountdownText }}
      </p>
      <p v-else-if="!loading && pagedItems.length === 0" class="press-desc">
        검색 결과가 없습니다.
      </p>
      <ul v-else class="press-list">
        <li v-for="item in pagedItems" :key="item.id" class="press-item">
          <a
            :href="item.link"
            target="_blank"
            rel="noopener noreferrer"
            class="press-thumb"
            :style="{ backgroundImage: `url('${item.thumb}')` }"
            :aria-label="item.title"
          ></a>
          <div class="press-body">
            <span class="press-date">{{ item.press }}</span>
            <h3 class="press-title">
              <a :href="item.link" target="_blank" rel="noopener noreferrer">{{ item.title }}</a>
            </h3>
            <p class="press-desc">{{ item.press }} · 원문 기사 보기</p>
          </div>
        </li>
      </ul>

      <!-- Pagination -->
      <nav v-if="pageCount > 1" class="pagination" aria-label="페이지 이동">
        <button
          type="button"
          class="page-arrow"
          aria-label="이전"
          :disabled="page === 1"
          @click="goPage(page - 1)"
        >
          ‹
        </button>
        <button
          v-for="n in pageCount"
          :key="n"
          type="button"
          class="page-num"
          :class="{ 'is-active': page === n }"
          :aria-current="page === n ? 'page' : undefined"
          @click="goPage(n)"
        >
          {{ n }}
        </button>
        <button
          type="button"
          class="page-arrow"
          aria-label="다음"
          :disabled="page === pageCount"
          @click="goPage(page + 1)"
        >
          ›
        </button>
      </nav>

      <!-- Search -->
      <form class="press-search" @submit.prevent="doSearch">
        <select v-model="searchScope" class="search-select" aria-label="검색 범위">
          <option>제목</option>
        </select>
        <input
          v-model="keyword"
          type="text"
          class="search-input"
          placeholder="검색어를 입력하세요"
          aria-label="반려생활 주거 뉴스 검색어"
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
import { computed, onBeforeUnmount, onMounted, ref } from 'vue';
import { apiFetch, queryString } from '../api';

const NEWS_LOAD_ESTIMATED_SECONDS = 25;
const page = ref(1);
const pageSize = 5;
const keyword = ref('반려동물 주거');
const searchScope = ref('제목');
const loading = ref(false);
const errorMessage = ref('');
const newsLoadSecondsRemaining = ref(NEWS_LOAD_ESTIMATED_SECONDS);
let newsLoadCountdownTimer;

// 썸네일은 데이터가 아니라 화면 장식 — 부동산 스톡 이미지를 인덱스로 순환
const THUMBS = [
  'https://images.unsplash.com/photo-1486406146926-c627a92ad1ab?q=80&w=800&auto=format&fit=crop',
  'https://images.unsplash.com/photo-1560518883-ce09059eeffa?q=80&w=800&auto=format&fit=crop',
  'https://images.unsplash.com/photo-1554995207-c18c203602cb?q=80&w=800&auto=format&fit=crop',
  'https://images.unsplash.com/photo-1512917774080-9991f1c4c750?q=80&w=800&auto=format&fit=crop',
  'https://images.unsplash.com/photo-1448630360428-65456885c650?q=80&w=800&auto=format&fit=crop',
];

const pressItems = ref([]);

const pageCount = computed(() => Math.max(1, Math.ceil(pressItems.value.length / pageSize)));
const pagedItems = computed(() =>
  pressItems.value.slice((page.value - 1) * pageSize, page.value * pageSize)
);
const newsLoadCountdownText = computed(() =>
  newsLoadSecondsRemaining.value > 0
    ? `약 ${newsLoadSecondsRemaining.value}초 남음`
    : '마무리 중입니다.'
);

function goPage(n) {
  if (n >= 1 && n <= pageCount.value) {
    page.value = n;
  }
}

async function loadNews() {
  loading.value = true;
  errorMessage.value = '';
  startNewsLoadCountdown();
  try {
    const rows = await apiFetch(`/news${queryString({ q: keyword.value.trim() })}`);
    pressItems.value = rows.map((row, index) => ({
      id: row.id ?? index,
      title: row.title,
      press: row.press,
      link: row.link,
      thumb: row.imageUrl || THUMBS[index % THUMBS.length],
    }));
    page.value = 1;
  } catch (error) {
    errorMessage.value = error.message || '반려생활 주거 뉴스를 불러오지 못했습니다.';
    pressItems.value = [];
  } finally {
    loading.value = false;
    stopNewsLoadCountdown();
  }
}

function startNewsLoadCountdown() {
  stopNewsLoadCountdown();
  newsLoadSecondsRemaining.value = NEWS_LOAD_ESTIMATED_SECONDS;
  newsLoadCountdownTimer = window.setInterval(() => {
    newsLoadSecondsRemaining.value = Math.max(0, newsLoadSecondsRemaining.value - 1);
  }, 1000);
}

function stopNewsLoadCountdown() {
  if (newsLoadCountdownTimer) {
    window.clearInterval(newsLoadCountdownTimer);
    newsLoadCountdownTimer = undefined;
  }
}

function doSearch() {
  loadNews();
}

onMounted(loadNews);
onBeforeUnmount(stopNewsLoadCountdown);
</script>

<style scoped>
.page-num,
.page-arrow {
  border: 0;
  background: transparent;
  padding: 0;
  cursor: pointer;
}

.page-num:focus-visible,
.page-arrow:focus-visible {
  background: #f0f1f3;
}

.page-arrow:disabled,
.page-arrow:disabled:hover {
  color: #bbb;
  background: transparent;
  cursor: not-allowed;
}
</style>
