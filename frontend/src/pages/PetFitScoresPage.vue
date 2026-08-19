<script setup>
import { computed, ref } from 'vue';
import { apiFetch, queryString } from '../api';
import PetFitScoreCard from '../components/PetFitScoreCard.vue';
import PetFitWeightPanel from '../components/PetFitWeightPanel.vue';
import RegionSelectors from '../components/RegionSelectors.vue';
import { auth } from '../stores/auth';
import {
  DEFAULT_WEIGHTS,
  categoriesFromScores,
  computePersonalTotal,
  gradeOf,
  toDisplayWeights,
  toServerWeights,
} from '../utils/pet-fit-score';
import { petAllowedValue, petPolicyFromCompatibility, petPolicyStatus } from '../utils/pet-policy';
import { formatKrw } from '../utils/price';

const selectedRegion = ref({
  sido: '',
  sidoName: '',
  gugun: '',
  gugunName: '',
  dong: '',
  dongName: '',
});
const weights = ref({ ...DEFAULT_WEIGHTS });
const results = ref([]);
const searched = ref(false);
const loading = ref(false);
const errorMessage = ref('');
const weightsSaving = ref(false);
const weightsMessage = ref('');
// 매물(중개사 등록) / 실거래가(공공데이터) 구분 검색. 기본은 둘 다(전체).
const showProperties = ref(true);
const showDeals = ref(true);

// 각 매물의 카테고리 점수 × 내 가중치 → 개인화 종합점수로 정렬. 슬라이더를 움직이면 즉시 재정렬된다.
const rankedResults = computed(() => {
  return results.value
    .map((property) => {
      const categories = categoriesFromScores(property.categories);
      const petPolicy =
        property.petPolicy ||
        (Object.prototype.hasOwnProperty.call(property, 'petAllowed')
          ? { petAllowed: property.petAllowed }
          : petPolicyFromCompatibility(property.policyCompatibility));
      const policyStatus = petPolicyStatus(petPolicy);
      const total =
        petAllowedValue(petPolicy) === true && property.scored
          ? computePersonalTotal(categories, weights.value)
          : null;
      return {
        property,
        petPolicy,
        categories,
        total,
        grade: gradeOf(total),
        emptyLabel: policyStatus.key === 'allowed' ? '점수 미산정' : policyStatus.label,
        cardScore: { calculated: property.scored, categories },
      };
    })
    .sort((a, b) => {
      if (a.total === null) return 1;
      if (b.total === null) return -1;
      return b.total - a.total;
    });
});

async function loadMyWeights() {
  if (!auth.isAuthenticated) {
    weights.value = { ...DEFAULT_WEIGHTS };
    return;
  }
  try {
    const saved = await apiFetch('/me/pet-fit-weights');
    weights.value = { ...DEFAULT_WEIGHTS, ...toDisplayWeights(saved) };
  } catch {
    weights.value = { ...DEFAULT_WEIGHTS };
  }
}

async function search() {
  loading.value = true;
  errorMessage.value = '';
  try {
    const include =
      showProperties.value && showDeals.value ? 'all' : showDeals.value ? 'deals' : 'properties';
    const params = {
      sido: selectedRegion.value.sidoName,
      sigungu: selectedRegion.value.gugunName,
      // 실거래가는 시도/시군구 코드로 거른다(동명만으로는 타 지역 동명 중복이 섞임).
      sidoCode: selectedRegion.value.sido,
      sigunguCode: selectedRegion.value.gugun,
      eupmyeondong: selectedRegion.value.dongName,
      include,
    };
    results.value =
      !showProperties.value && !showDeals.value
        ? []
        : await apiFetch(`/pet-fit-search${queryString(params)}`);
    searched.value = true;
  } catch (error) {
    errorMessage.value = error.message || '매물을 불러오지 못했습니다.';
    results.value = [];
  } finally {
    loading.value = false;
  }
}

async function saveMyWeights() {
  if (!auth.isAuthenticated) {
    return;
  }
  weightsSaving.value = true;
  weightsMessage.value = '';
  try {
    await apiFetch('/me/pet-fit-weights', {
      method: 'PUT',
      body: JSON.stringify(toServerWeights(weights.value)),
    });
    weightsMessage.value = '가중치를 저장했습니다.';
  } catch (error) {
    weightsMessage.value = error.message || '가중치를 저장하지 못했습니다.';
  } finally {
    weightsSaving.value = false;
  }
}

function priceText(property) {
  switch (property.tradeType) {
    case 'SALE':
      return `매매 ${formatKrw(property.saleAmount)}`;
    case 'JEONSE':
      return `전세 ${formatKrw(property.depositAmount)}`;
    case 'MONTHLY_RENT':
      return `월세 ${formatKrw(property.depositAmount)} / ${formatKrw(property.monthlyRent)}`;
    default:
      return '-';
  }
}

loadMyWeights();
</script>

<template>
  <section class="container py-4">
    <header class="mb-3">
      <p class="pet-fit-eyebrow">PET-FRIENDLY HOME MATCH</p>
      <h1 class="h4 fw-bold mb-1">우리 아이와 살기 좋은 집</h1>
      <p class="text-muted mb-0">
        반려동물의 크기와 생활 방식에 맞춰 기준을 조정하면, 매물이
        <strong>펫자리 적합도</strong> 순으로 정렬됩니다. 실제 반려동물 허용 조건은 중개사와 다시
        확인하세요.
      </p>
    </header>

    <div class="bg-light border rounded p-3 mb-4">
      <RegionSelectors v-model="selectedRegion" column-class="col-md-3">
        <div class="col-md-2 d-flex align-items-end">
          <button class="btn btn-primary w-100" type="button" :disabled="loading" @click="search">
            {{ loading ? '조회 중…' : '조회' }}
          </button>
        </div>
      </RegionSelectors>
      <div class="mt-3 d-flex flex-wrap gap-3 align-items-center">
        <span class="small fw-semibold">검색 대상</span>
        <div class="form-check form-check-inline mb-0">
          <input id="chk-props" v-model="showProperties" class="form-check-input" type="checkbox" />
          <label class="form-check-label" for="chk-props">등록 매물 (집주인·중개사)</label>
        </div>
        <div class="form-check form-check-inline mb-0">
          <input id="chk-deals" v-model="showDeals" class="form-check-input" type="checkbox" />
          <label class="form-check-label" for="chk-deals">실거래가 (공공데이터)</label>
        </div>
      </div>
    </div>

    <div class="row g-4">
      <div class="col-lg-4">
        <PetFitWeightPanel
          v-model="weights"
          :saving="weightsSaving"
          :can-save="auth.isAuthenticated"
          @save="saveMyWeights"
        />
        <p v-if="weightsMessage" class="small text-success mt-2 mb-0" role="status">
          {{ weightsMessage }}
        </p>
      </div>

      <div class="col-lg-8">
        <p v-if="errorMessage" class="alert alert-danger" role="alert">{{ errorMessage }}</p>

        <p v-if="!searched" class="text-muted">지역을 선택하고 조회 버튼을 누르세요.</p>
        <p v-else-if="!rankedResults.length" class="text-muted">
          조건에 맞는 결과가 없습니다. 검색 대상(매물·실거래가)을 바꿔 보세요.
        </p>

        <ul v-else class="list-unstyled d-flex flex-column gap-3 mb-0">
          <li
            v-for="(row, index) in rankedResults"
            :key="`${row.property.source}-${row.property.id}`"
            class="result-card"
          >
            <div class="result-card__head">
              <span class="result-card__rank" aria-hidden="true">{{ index + 1 }}</span>
              <div class="result-card__info">
                <strong class="result-card__title">
                  <span
                    class="result-card__src"
                    :class="
                      row.property.source === 'DEAL'
                        ? 'result-card__src--deal'
                        : 'result-card__src--prop'
                    "
                  >
                    {{ row.property.source === 'DEAL' ? '실거래' : '매물' }}
                  </span>
                  {{ row.property.title }}
                </strong>
                <span class="result-card__meta">{{ priceText(row.property) }}</span>
                <span class="result-card__addr">{{ row.property.address }}</span>
              </div>
              <div v-if="row.total !== null" class="result-card__score">
                <span class="result-card__score-num">{{ Math.round(row.total) }}</span>
                <span class="result-card__score-grade">{{ row.grade }}등급</span>
              </div>
              <span v-else class="result-card__score-empty">{{ row.emptyLabel }}</span>
            </div>
            <PetFitScoreCard
              :score="row.cardScore"
              :weights="weights"
              :pet-policy="row.petPolicy"
            />
          </li>
        </ul>
      </div>
    </div>
  </section>
</template>

<style scoped>
.pet-fit-eyebrow {
  margin: 0 0 0.25rem;
  color: #146c5b;
  font-size: 0.75rem;
  font-weight: 800;
  letter-spacing: 0.12em;
}

.result-card {
  border: 1px solid #e3e6eb;
  border-radius: 12px;
  padding: 14px;
  background: #fff;
}

.result-card__head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.result-card__rank {
  flex: 0 0 auto;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: #2f6f4f;
  color: #fff;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 0.85rem;
}

.result-card__info {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.result-card__title {
  font-size: 0.98rem;
}

.result-card__src {
  display: inline-block;
  font-size: 0.68rem;
  font-weight: 700;
  padding: 1px 6px;
  border-radius: 4px;
  margin-right: 4px;
  vertical-align: middle;
}

.result-card__src--prop {
  background: #e7f1ec;
  color: #2f6f4f;
}

.result-card__src--deal {
  background: #eae7f3;
  color: #5b4b8a;
}

.result-card__meta {
  color: #c0392b;
  font-size: 0.85rem;
  font-weight: 600;
}

.result-card__addr {
  color: #8a8f98;
  font-size: 0.8rem;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.result-card__score {
  margin-left: auto;
  text-align: right;
  display: flex;
  flex-direction: column;
  line-height: 1.1;
}

.result-card__score-num {
  font-size: 1.6rem;
  font-weight: 800;
  color: #2f6f4f;
}

.result-card__score-grade {
  font-size: 0.78rem;
  color: #6c757d;
}

.result-card__score-empty {
  margin-left: auto;
  color: #8a8f98;
  font-size: 0.82rem;
}
</style>
