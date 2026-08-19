<script setup>
defineProps({
  reviews: { type: Array, default: () => [] },
});

function stars(count) {
  const filled = Math.max(0, Math.min(5, count));
  return '★'.repeat(filled) + '☆'.repeat(5 - filled);
}

function formatDate(value) {
  return value ? String(value).slice(0, 10) : '';
}
</script>

<template>
  <div class="review-list">
    <p v-if="!reviews.length" class="review-list__empty">
      아직 등록된 후기가 없습니다. 첫 후기를 남겨보세요.
    </p>
    <ul v-else class="review-list__items">
      <li v-for="review in reviews" :key="review.id" class="review-item">
        <div class="review-item__head">
          <span class="review-item__rating" :aria-label="`전체 별점 5점 만점에 ${review.rating}점`">
            <span aria-hidden="true">{{ stars(review.rating) }}</span>
            <strong>{{ review.rating }}/5</strong>
          </span>
          <span
            v-if="review.petLivingRating"
            class="review-item__pet-living"
            :aria-label="`반려생활 만족도 5점 만점에 ${review.petLivingRating}점`"
          >
            반려생활 {{ review.petLivingRating }}/5
          </span>
        </div>
        <p class="review-item__content">{{ review.content }}</p>
        <p class="review-item__meta">
          <span>{{ review.authorName }}</span>
          <span>{{ formatDate(review.createdAt) }}</span>
        </p>
      </li>
    </ul>
  </div>
</template>

<style scoped>
.review-list__empty {
  margin: 0;
  color: #6b7280;
  font-size: 0.9rem;
}

.review-list__items {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
  max-height: 240px;
  overflow-y: auto;
}

.review-item {
  border: 1px solid #e5e7eb;
  border-radius: 10px;
  padding: 0.6rem 0.75rem;
  background: #fff;
}

.review-item__head {
  display: flex;
  align-items: center;
  gap: 0.6rem;
  flex-wrap: wrap;
}

.review-item__rating {
  display: inline-flex;
  align-items: center;
  gap: 0.3rem;
  color: #d6932f;
  font-size: 0.95rem;
}

.review-item__rating strong {
  color: #374151;
  font-size: 0.85rem;
}

.review-item__pet-living {
  font-size: 0.78rem;
  color: #0d5b4d;
  background: #e8f5f1;
  border-radius: 999px;
  padding: 0.1rem 0.5rem;
}

.review-item__content {
  margin: 0.4rem 0 0.3rem;
  font-size: 0.9rem;
  color: #1f2937;
  white-space: pre-wrap;
  word-break: break-word;
}

.review-item__meta {
  margin: 0;
  display: flex;
  justify-content: space-between;
  font-size: 0.78rem;
  color: #9ca3af;
}
</style>
