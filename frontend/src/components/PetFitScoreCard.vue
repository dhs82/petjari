<script setup>
import { computed } from 'vue';
import PetPolicyBadge from './PetPolicyBadge.vue';
import {
  computePersonalTotal,
  gradeOf,
  gradeColor,
  normalizeCategoryList,
} from '../utils/pet-fit-score';
import { petPolicyFromCompatibility, petPolicyStatus } from '../utils/pet-policy';

const props = defineProps({
  // 백엔드 /api/properties/{id}/pet-fit-score 응답
  score: { type: Object, default: null },
  // 사용자 가중치 — 슬라이더로 바뀌면 종합점수 즉시 갱신
  weights: { type: Object, required: true },
  petPolicy: { type: [Object, Boolean], default: null },
});

const categories = computed(() => normalizeCategoryList(props.score?.categories ?? []));
const effectivePolicy = computed(() =>
  props.petPolicy === null || props.petPolicy === undefined
    ? petPolicyFromCompatibility(props.score?.policyCompatibility)
    : props.petPolicy
);
const policyStatus = computed(() => petPolicyStatus(effectivePolicy.value));

const total = computed(() => {
  if (policyStatus.value.key !== 'allowed' || !props.score?.calculated) {
    return null;
  }
  return computePersonalTotal(categories.value, props.weights);
});

const grade = computed(() => gradeOf(total.value));
const gradeBadgeColor = computed(() => gradeColor(grade.value));
const totalLabel = computed(() => (total.value === null ? '–' : Math.round(total.value)));
</script>

<template>
  <section class="score-card" aria-labelledby="score-card-title">
    <header class="score-card__head">
      <h3 id="score-card-title" class="score-card__title">펫자리 적합도</h3>
      <PetPolicyBadge :policy="effectivePolicy" compact />
      <div v-if="policyStatus.key === 'allowed' && total !== null" class="score-card__total">
        <span class="score-card__number" aria-label="종합 점수 100점 만점">{{ totalLabel }}</span>
        <span class="score-card__denominator">/ 100</span>
        <span
          class="score-card__grade"
          :style="{ backgroundColor: gradeBadgeColor }"
          :aria-label="`등급 ${grade}`"
        >
          {{ grade }}등급
        </span>
      </div>
    </header>

    <p v-if="policyStatus.key !== 'allowed'" class="score-card__empty">
      {{ policyStatus.description }}
    </p>
    <p v-else-if="!score || !score.calculated" class="score-card__empty">
      아직 반려생활 적합도가 산정되지 않았습니다.
    </p>

    <ul v-else-if="policyStatus.key === 'allowed'" class="score-card__list">
      <li v-for="category in categories" :key="category.key" class="score-card__row">
        <div class="score-card__row-head">
          <span class="score-card__label">{{ category.label }}</span>
          <span class="score-card__weight">가중치 {{ weights[category.key] ?? 0 }}</span>
          <span class="score-card__value">
            {{ category.available ? `${Math.round(category.score)}점` : '정보 없음' }}
          </span>
        </div>
        <div
          class="score-card__bar"
          role="progressbar"
          :aria-valuenow="category.available ? Math.round(category.score) : 0"
          aria-valuemin="0"
          aria-valuemax="100"
          :aria-label="`${category.label} 점수`"
        >
          <span
            class="score-card__bar-fill"
            :class="{ 'score-card__bar-fill--unknown': !category.available }"
            :style="{ width: `${category.available ? category.score : 0}%` }"
          ></span>
        </div>
      </li>
    </ul>

    <p v-if="policyStatus.key === 'allowed' && score && score.calculated" class="score-card__hint">
      가중치를 조정하면 우리 반려동물에게 맞는 종합 점수로 바뀝니다.
    </p>
  </section>
</template>

<style scoped>
.score-card {
  border: 1px solid #e3e6eb;
  border-radius: 12px;
  padding: 16px;
  background: #fff;
}

.score-card__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.score-card__title {
  font-size: 1rem;
  font-weight: 700;
  margin: 0;
}

.score-card__total {
  display: flex;
  align-items: baseline;
  gap: 6px;
}

.score-card__number {
  font-size: 1.8rem;
  font-weight: 800;
  line-height: 1;
}

.score-card__denominator {
  color: #6c757d;
  font-size: 0.85rem;
}

.score-card__grade {
  margin-left: 6px;
  padding: 2px 8px;
  border-radius: 999px;
  color: #fff;
  font-size: 0.8rem;
  font-weight: 700;
}

.score-card__empty {
  color: #6c757d;
  font-size: 0.9rem;
  margin: 0;
}

.score-card__list {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.score-card__row-head {
  display: flex;
  align-items: baseline;
  gap: 8px;
  font-size: 0.85rem;
  margin-bottom: 4px;
}

.score-card__label {
  font-weight: 600;
}

.score-card__weight {
  color: #8a8f98;
  font-size: 0.78rem;
}

.score-card__value {
  margin-left: auto;
  font-variant-numeric: tabular-nums;
}

.score-card__bar {
  height: 8px;
  background: #eef1f5;
  border-radius: 999px;
  overflow: hidden;
}

.score-card__bar-fill {
  display: block;
  height: 100%;
  background: #146c5b;
  border-radius: 999px;
  transition: width 0.2s ease;
}

.score-card__bar-fill--unknown {
  background: repeating-linear-gradient(45deg, #d7dbe0, #d7dbe0 4px, #e9edf1 4px, #e9edf1 8px);
}

.score-card__hint {
  margin: 12px 0 0;
  font-size: 0.78rem;
  color: #8a8f98;
}
</style>
