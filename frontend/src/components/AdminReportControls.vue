<template>
  <section class="adm-summary" aria-label="신고 상태 요약">
    <div class="adm-stat is-accent">
      <p class="s-k">전체 신고</p>
      <p class="s-v">{{ totalCount }}<small>건</small></p>
    </div>
    <div v-for="stat in statusStats" :key="stat.value" class="adm-stat">
      <p class="s-k">{{ stat.label }}</p>
      <p class="s-v">{{ stat.count }}<small>건</small></p>
    </div>
  </section>

  <div class="board-cats" aria-label="신고 상태 필터">
    <button
      type="button"
      class="cat"
      :class="{ 'is-active': statusFilter === 'ALL' }"
      :aria-pressed="statusFilter === 'ALL'"
      @click="$emit('update:statusFilter', 'ALL')"
    >
      전체
    </button>
    <button
      v-for="option in reportStatusOptions"
      :key="option.value"
      type="button"
      class="cat"
      :class="{ 'is-active': statusFilter === option.value }"
      :aria-pressed="statusFilter === option.value"
      @click="$emit('update:statusFilter', option.value)"
    >
      {{ option.label }}
    </button>
  </div>

  <div class="board-toolbar">
    <p class="board-total" role="status" aria-live="polite">
      전체 <strong>{{ visibleCount }}</strong
      >건{{ loading ? ' · 불러오는 중…' : '' }}
    </p>
    <button
      type="button"
      class="btn-write admin-reports-refresh"
      :disabled="loading"
      aria-label="신고 목록 새로고침"
      @click="$emit('refresh')"
    >
      <svg
        viewBox="0 0 24 24"
        width="16"
        height="16"
        fill="none"
        stroke="currentColor"
        stroke-width="2"
        aria-hidden="true"
      >
        <path d="M20 11a8.1 8.1 0 0 0-15.5-2M4 5v4h4"></path>
        <path d="M4 13a8.1 8.1 0 0 0 15.5 2M20 19v-4h-4"></path>
      </svg>
      {{ loading ? '불러오는 중…' : '새로고침' }}
    </button>
  </div>
</template>

<script setup>
defineProps({
  loading: { type: Boolean, default: false },
  statusStats: { type: Array, required: true },
  reportStatusOptions: { type: Array, required: true },
  statusFilter: { type: String, required: true },
  visibleCount: { type: Number, required: true },
  totalCount: { type: Number, required: true },
});

defineEmits(['refresh', 'update:statusFilter']);
</script>

<style scoped>
/* 신고는 항목이 5개(전체 + 4상태)라 매물(4개)용 기본 4컬럼을 5컬럼으로 늘려 한 줄에 배치 */
.adm-summary {
  grid-template-columns: repeat(5, minmax(0, 1fr));
}

.admin-reports-refresh:disabled {
  cursor: not-allowed;
  opacity: 0.65;
}

@media (max-width: 767px) {
  .adm-summary {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .admin-reports-refresh {
    justify-content: center;
  }
}
</style>
