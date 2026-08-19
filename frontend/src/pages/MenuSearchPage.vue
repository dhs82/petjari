<template>
  <section class="page-hero board-hero">
    <div class="page-hero-overlay"></div>
    <svg class="board-deco" viewBox="0 0 200 200" fill="none" aria-hidden="true">
      <circle cx="64" cy="70" r="32" stroke="rgba(255,255,255,0.24)" stroke-width="8" />
      <line
        x1="88"
        y1="94"
        x2="132"
        y2="138"
        stroke="rgba(255,255,255,0.24)"
        stroke-width="10"
        stroke-linecap="round"
      />
      <rect
        x="132"
        y="48"
        width="34"
        height="94"
        stroke="rgba(255,255,255,0.18)"
        stroke-width="6"
      />
    </svg>
    <div class="page-hero-inner">
      <p class="page-hero-label">SEARCH</p>
      <h2 class="page-hero-title">메뉴 검색</h2>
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
        <span>탐색</span>
        <span class="bc-sep">›</span>
        <span class="bc-current">메뉴 검색</span>
      </div>
    </div>
  </section>

  <main class="board menu-search-page">
    <div class="pp">
      <div class="section-head section-head--left">
        <p class="section-head-light">PETJARI</p>
        <p class="section-head-bold">찾고 싶은 메뉴를 입력하세요</p>
      </div>

      <section class="menu-search-card" aria-labelledby="menu-search-title">
        <h3 id="menu-search-title" class="visually-hidden">메뉴 검색 입력</h3>
        <label for="menu-search-input" class="menu-search-label">검색어</label>
        <div class="menu-search-box">
          <svg
            viewBox="0 0 24 24"
            width="22"
            height="22"
            fill="none"
            stroke="currentColor"
            stroke-width="1.8"
            aria-hidden="true"
          >
            <circle cx="11" cy="11" r="7"></circle>
            <line x1="16.5" y1="16.5" x2="21" y2="21"></line>
          </svg>
          <input
            id="menu-search-input"
            ref="searchInput"
            v-model.trim="keyword"
            type="search"
            autocomplete="off"
            placeholder="예: 매물 등록, 기사 분석, 신고 처리, 관심 매물"
            @input="resetPage"
          />
          <button v-if="keyword" type="button" class="menu-clear" @click="clearKeyword">
            지우기
          </button>
        </div>

        <div class="menu-category-tabs" aria-label="메뉴 카테고리">
          <button
            v-for="category in categories"
            :key="category"
            type="button"
            class="menu-chip"
            :class="{ 'is-active': selectedCategory === category }"
            :aria-pressed="String(selectedCategory === category)"
            @click="selectCategory(category)"
          >
            {{ category }}
          </button>
        </div>
      </section>

      <div class="menu-result-head" aria-live="polite">
        <div>
          <p>
            <strong>{{ filteredMenus.length }}</strong
            >개의 메뉴를 찾았습니다.
          </p>
          <span v-if="keyword">검색어: {{ keyword }}</span>
        </div>
        <div class="menu-view-switch" aria-label="검색 결과 보기 방식">
          <button
            type="button"
            :class="{ 'is-active': viewMode === 'table' }"
            :aria-pressed="String(viewMode === 'table')"
            @click="viewMode = 'table'"
          >
            게시판형
          </button>
          <button
            type="button"
            :class="{ 'is-active': viewMode === 'card' }"
            :aria-pressed="String(viewMode === 'card')"
            @click="viewMode = 'card'"
          >
            카드형
          </button>
        </div>
      </div>

      <section
        v-if="filteredMenus.length && viewMode === 'table'"
        class="menu-result-table-wrap"
        aria-label="메뉴 검색 결과 게시판형"
      >
        <table class="board-table menu-result-table">
          <thead>
            <tr>
              <th>메뉴</th>
              <th>분류</th>
              <th>설명</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="menu in pagedMenus" :key="menu.path">
              <td class="menu-table-title">
                <RouterLink :to="menu.path">{{ menu.title }}</RouterLink>
              </td>
              <td>
                <span class="menu-category" :class="getCategoryTone(menu.category)">{{
                  menu.category
                }}</span>
              </td>
              <td class="menu-table-summary">{{ menu.summary }}</td>
            </tr>
          </tbody>
        </table>
      </section>

      <section
        v-else-if="filteredMenus.length"
        class="menu-result-grid"
        aria-label="메뉴 검색 결과 카드형"
      >
        <RouterLink
          v-for="menu in pagedMenus"
          :key="menu.path"
          :to="menu.path"
          class="menu-result-card"
        >
          <div class="menu-result-top">
            <span class="menu-category" :class="getCategoryTone(menu.category)">{{
              menu.category
            }}</span>
          </div>
          <h3>{{ menu.title }}</h3>
          <p>{{ menu.summary }}</p>
        </RouterLink>
      </section>

      <nav
        v-if="filteredMenus.length && totalPages > 1"
        class="menu-pagination"
        aria-label="검색 결과 페이지"
      >
        <button type="button" :disabled="activePage === 1" @click="setPage(activePage - 1)">
          이전
        </button>
        <button
          v-for="page in pageNumbers"
          :key="page"
          type="button"
          :class="{ 'is-active': activePage === page }"
          :aria-current="activePage === page ? 'page' : undefined"
          @click="setPage(page)"
        >
          {{ page }}
        </button>
        <button
          type="button"
          :disabled="activePage === totalPages"
          @click="setPage(activePage + 1)"
        >
          다음
        </button>
      </nav>

      <section v-if="!filteredMenus.length" class="menu-empty" aria-label="검색 결과 없음">
        <p>일치하는 메뉴가 없습니다.</p>
        <span>다른 단어로 검색하거나 카테고리를 전체로 바꿔보세요.</span>
      </section>
    </div>
  </main>
</template>

<script setup>
import { useRouter } from 'vue-router';
import { useMenuSearch } from '../composables/useMenuSearch';

const router = useRouter();
const {
  activePage,
  categories,
  clearKeyword,
  filteredMenus,
  getCategoryTone,
  keyword,
  pagedMenus,
  pageNumbers,
  resetPage,
  searchInput,
  selectCategory,
  selectedCategory,
  setPage,
  totalPages,
  viewMode,
} = useMenuSearch(router);
</script>
