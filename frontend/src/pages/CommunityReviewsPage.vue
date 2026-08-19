<template>
  <main class="community-reviews-page" aria-labelledby="community-reviews-title">
    <div class="container community-reviews-page__shell">
      <section class="community-reviews-hero">
        <p class="community-reviews-hero__eyebrow">FR-050</p>
        <h1 id="community-reviews-title">후기와 검증</h1>
        <p>실거주자가 남긴 반려동물 정책과 생활권 경험을 한곳에서 확인합니다.</p>
      </section>

      <AlertMessage :message="errorMessage" type="danger" />

      <section class="community-reviews-stats" aria-label="후기 요약">
        <article>
          <span>전체 후기</span>
          <strong>{{ reviews.length }}</strong>
        </article>
        <article>
          <span>평균 별점</span>
          <strong>{{ averageRating }}</strong>
        </article>
        <article>
          <span>반려생활 평가</span>
          <strong>{{ petLivingCount }}</strong>
        </article>
      </section>

      <section class="community-reviews-panel" aria-live="polite">
        <div v-if="loading" class="community-reviews-empty">후기를 불러오는 중입니다.</div>
        <div v-else-if="!reviews.length" class="community-reviews-empty">
          아직 등록된 후기가 없습니다.
        </div>
        <ul v-else class="community-review-list">
          <li v-for="review in reviews" :key="review.id" class="community-review-card">
            <div class="community-review-card__head">
              <div>
                <strong>{{ review.propertyTitle || '매물 정보 없음' }}</strong>
                <span>{{ review.propertyAddress || '-' }}</span>
              </div>
              <span
                class="community-review-card__rating"
                :aria-label="`전체 별점 5점 만점에 ${review.rating}점`"
              >
                <span aria-hidden="true">{{ stars(review.rating) }}</span>
                {{ review.rating }}/5
              </span>
            </div>
            <p>{{ review.content }}</p>
            <div class="community-review-card__meta">
              <span>작성자 {{ review.authorName || '-' }}</span>
              <span v-if="review.petLivingRating">반려생활 {{ review.petLivingRating }}/5</span>
              <span>{{ formatDate(review.createdAt) }}</span>
            </div>
          </li>
        </ul>
      </section>
    </div>
  </main>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue';
import { apiFetch } from '../api';
import AlertMessage from '../components/AlertMessage.vue';

const reviews = ref([]);
const loading = ref(false);
const errorMessage = ref('');

const petLivingCount = computed(
  () => reviews.value.filter((review) => review.petLivingRating).length
);
const averageRating = computed(() => {
  if (!reviews.value.length) {
    return '-';
  }
  const total = reviews.value.reduce((sum, review) => sum + Number(review.rating || 0), 0);
  return (total / reviews.value.length).toFixed(1);
});

function stars(count) {
  const filled = Math.max(0, Math.min(5, Number(count || 0)));
  return '★'.repeat(filled) + '☆'.repeat(5 - filled);
}

function formatDate(value) {
  return value ? String(value).replace('T', ' ').slice(0, 16) : '-';
}

async function loadReviews() {
  loading.value = true;
  errorMessage.value = '';
  try {
    reviews.value = await apiFetch('/reviews');
  } catch (error) {
    errorMessage.value = error.message || '후기를 불러오지 못했습니다.';
  } finally {
    loading.value = false;
  }
}

onMounted(loadReviews);
</script>

<style scoped>
.community-reviews-page {
  min-height: 100vh;
  padding: 2rem 0 3rem;
  background:
    radial-gradient(circle at 12% 10%, rgba(47, 111, 79, 0.16), transparent 28rem),
    linear-gradient(135deg, #f5f7ef 0%, #eef5f8 100%);
}

.community-reviews-page__shell {
  display: flex;
  flex-direction: column;
  gap: 1rem;
}

.community-reviews-hero,
.community-reviews-stats article,
.community-reviews-panel,
.community-review-card {
  border: 1px solid rgba(33, 60, 51, 0.14);
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.92);
  box-shadow: 0 18px 48px rgba(31, 45, 61, 0.08);
}

.community-reviews-hero {
  padding: 1.5rem;
  background: linear-gradient(135deg, #214c38 0%, #2f6f4f 62%, #b6d6bf 100%);
  color: #fff;
}

.community-reviews-hero h1 {
  margin: 0 0 0.4rem;
  font-size: clamp(1.8rem, 3vw, 2.5rem);
}

.community-reviews-hero p {
  max-width: 54rem;
  margin: 0;
}

.community-reviews-hero__eyebrow {
  margin-bottom: 0.35rem;
  color: #d8f3dc;
  font-size: 0.85rem;
  font-weight: 800;
  letter-spacing: 0.08em;
}

.community-reviews-stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 0.8rem;
}

.community-reviews-stats article,
.community-reviews-panel,
.community-review-card {
  padding: 1rem;
}

.community-reviews-stats span,
.community-review-card span {
  color: #5f6f66;
}

.community-reviews-stats strong {
  display: block;
  margin-top: 0.25rem;
  color: #173527;
  font-size: 1.8rem;
}

.community-reviews-empty {
  padding: 2rem;
  color: #5f6f66;
  text-align: center;
}

.community-review-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: grid;
  gap: 0.85rem;
}

.community-review-card__head,
.community-review-card__meta {
  display: flex;
  justify-content: space-between;
  gap: 0.75rem;
  flex-wrap: wrap;
}

.community-review-card strong,
.community-review-card span {
  display: block;
}

.community-review-card p {
  margin: 0.8rem 0;
  white-space: pre-wrap;
  word-break: break-word;
}

.community-review-card__rating {
  color: #d6932f;
  font-weight: 800;
}

@media (max-width: 767px) {
  .community-reviews-page {
    padding: 1.25rem 0 2rem;
  }

  .community-reviews-stats {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
