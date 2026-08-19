<template>
  <section class="page-hero board-hero" aria-labelledby="admin-reports-title">
    <div class="page-hero-overlay"></div>
    <svg class="board-deco" viewBox="0 0 200 200" fill="none" aria-hidden="true">
      <rect x="34" y="60" width="60" height="100" stroke="rgba(255,255,255,0.2)" stroke-width="6" />
      <rect
        x="106"
        y="40"
        width="60"
        height="120"
        stroke="rgba(255,255,255,0.16)"
        stroke-width="6"
      />
      <line
        x1="50"
        y1="84"
        x2="78"
        y2="84"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="5"
        stroke-linecap="round"
      />
      <line
        x1="50"
        y1="110"
        x2="78"
        y2="110"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="5"
        stroke-linecap="round"
      />
    </svg>
    <div class="page-hero-inner">
      <p class="page-hero-label">ADMIN</p>
      <h2 id="admin-reports-title" class="page-hero-title">신고 처리</h2>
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
        <span>관리자 페이지</span>
        <span class="bc-sep">›</span>
        <span class="bc-current">신고 처리</span>
      </div>
    </div>
  </section>

  <main class="board">
    <div class="board-inner">
      <AdminReportSection />
    </div>
  </main>
</template>

<script setup>
import AdminReportSection from '../components/AdminReportSection.vue';
</script>
