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

// 매물 상세용 간결 표시: 프로그레스바·세부 수치 없이 '점수 + 충족 항목 아이콘'만 보여준다.
const props = defineProps({
  // 백엔드 /api/properties/{id}/pet-fit-score 응답
  score: { type: Object, default: null },
  // 사용자 가중치 (개인 종합점수 계산용)
  weights: { type: Object, required: true },
  petPolicy: { type: [Object, Boolean], default: null },
});

// 카테고리 키 → 라벨·라인 아이콘(단일 path, 24x24 stroke)
const ICONS = {
  access: {
    label: '출입·엘리베이터',
    path: 'M7 3h10v18H7z M10 8l2-2 2 2 M10 16l2 2 2-2',
  },
  petMobilitySafety: {
    label: '이동·안전',
    path: 'M8 12l3 3 5-7 M4 4h16v16H4z',
  },
  veterinary: {
    label: '동물병원',
    path: 'M5 20V8l7-4 7 4v12 M3 20h18 M12 10v6 M9 13h6',
  },
  walkingParks: {
    label: '산책로·공원',
    path: 'M12 21V9 M7 13l5-10 5 10 M5 21h14',
  },
  dailyConvenience: {
    label: '생활 편의',
    path: 'M5 9l1-4h12l1 4 M6 9v10h12V9 M5 9h14 M10 19v-5h4v5',
  },
  petServices: {
    label: '펫 서비스',
    path: 'M8 12c-3 0-4 2-3 4 1 2 3 1 7 1s6 1 7-1c1-2 0-4-3-4 M7 8a2 2 0 1 0 0-4 M12 7a2 2 0 1 0 0-4 M17 8a2 2 0 1 0 0-4',
  },
  transit: {
    label: '대중교통',
    path: 'M6 4h12v12H6z M8 19h8 M9 8h6 M9 12h.01 M15 12h.01',
  },
};

const categories = computed(() => normalizeCategoryList(props.score?.categories ?? []));
const effectivePolicy = computed(() =>
  props.petPolicy === null || props.petPolicy === undefined
    ? petPolicyFromCompatibility(props.score?.policyCompatibility)
    : props.petPolicy
);
const policyStatus = computed(() => petPolicyStatus(effectivePolicy.value));

// 점수에 기여하는(충족된) 항목만: 정보가 있고 점수 > 0
const presentItems = computed(() =>
  categories.value
    .filter((category) => category.available && Number(category.score) > 0 && ICONS[category.key])
    .map((category) => ({ key: category.key, ...ICONS[category.key] }))
);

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
  <div class="acc-sum">
    <PetPolicyBadge :policy="effectivePolicy" />
    <div v-if="policyStatus.key === 'allowed' && total !== null" class="acc-sum__score">
      <span class="acc-sum__num" aria-label="종합 펫자리 적합도 100점 만점">{{ totalLabel }}</span>
      <span class="acc-sum__den">/ 100</span>
      <span
        class="acc-sum__grade"
        :style="{ backgroundColor: gradeBadgeColor }"
        :aria-label="`등급 ${grade}`"
        >{{ grade }}등급</span
      >
    </div>

    <p v-if="policyStatus.key !== 'allowed'" class="acc-sum__empty acc-sum__empty--policy">
      {{ policyStatus.description }}
    </p>
    <p v-else-if="!score || !score.calculated" class="acc-sum__empty">
      아직 반려생활 적합도가 산정되지 않았습니다.
    </p>
    <template v-else-if="policyStatus.key === 'allowed'">
      <ul v-if="presentItems.length" class="acc-sum__grid">
        <li v-for="item in presentItems" :key="item.key" class="acc-sum__tile">
          <span class="acc-sum__ico" aria-hidden="true">
            <svg
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="1.6"
              stroke-linecap="round"
              stroke-linejoin="round"
            >
              <path :d="item.path" />
            </svg>
          </span>
          <span class="acc-sum__label">{{ item.label }}</span>
        </li>
      </ul>
      <p v-else class="acc-sum__empty">표시할 반려생활 항목이 없습니다.</p>
    </template>
  </div>
</template>

<style scoped>
.acc-sum__score {
  display: flex;
  align-items: baseline;
  gap: 6px;
  margin: 16px 0;
}
.acc-sum__num {
  font-size: 2rem;
  font-weight: 800;
  line-height: 1;
  color: #111;
}
.acc-sum__den {
  color: #8a8f98;
  font-size: 0.85rem;
}
.acc-sum__grade {
  margin-left: 8px;
  padding: 3px 9px;
  border-radius: 999px;
  color: #fff;
  font-size: 0.78rem;
  font-weight: 700;
}
.acc-sum__empty {
  margin: 0;
  color: #8a8f98;
  font-size: 0.9rem;
}
.acc-sum__empty--policy {
  margin-top: 12px;
  line-height: 1.6;
}
.acc-sum__grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.acc-sum__tile {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 9px;
}
.acc-sum__ico {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 56px;
  height: 56px;
  border: 1px solid #e1e4e9;
  border-radius: 12px;
  background: #fafbfc;
  color: #444;
}
.acc-sum__ico svg {
  width: 28px;
  height: 28px;
}
.acc-sum__label {
  font-size: 12px;
  color: #555;
  text-align: center;
  line-height: 1.3;
}
@media (max-width: 540px) {
  .acc-sum__grid {
    grid-template-columns: repeat(3, 1fr);
  }
}
</style>
