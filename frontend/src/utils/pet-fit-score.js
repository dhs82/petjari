// Pet-fit score calculation for the presentation layer.
// The seven keys below are the canonical backend contract. Scores with no supporting data are
// excluded and the remaining weights are normalized, so the UI never presents missing data as 0.

export const CATEGORY_META = [
  { key: 'access', label: '출입·엘리베이터' },
  { key: 'petMobilitySafety', label: '반려동물 이동·안전' },
  { key: 'veterinary', label: '동물병원 접근성' },
  { key: 'walkingParks', label: '산책로·공원' },
  { key: 'dailyConvenience', label: '생활 편의' },
  { key: 'petServices', label: '반려동물 서비스' },
  { key: 'transit', label: '대중교통' },
];

export const DEFAULT_WEIGHTS = {
  access: 15,
  petMobilitySafety: 20,
  veterinary: 20,
  walkingParks: 15,
  dailyConvenience: 10,
  petServices: 10,
  transit: 10,
};

export const GRADE_COLORS = {
  A: '#146c5b',
  B: '#2f8f6f',
  C: '#a77d0d',
  D: '#d66a2f',
  F: '#c73e3a',
};

const META_BY_KEY = Object.fromEntries(CATEGORY_META.map((category) => [category.key, category]));

/**
 * Information-free categories are excluded from the weighted average.
 * @param {Array<{key:string, score:?number}>} categories
 * @param {Object<string, number>} weights
 * @returns {?number} 0-100, rounded to two decimal places
 */
export function computePersonalTotal(categories, weights) {
  let scoreWeightTotal = 0;
  let weightTotal = 0;
  for (const category of categories || []) {
    const weight = Number(weights?.[category.key]) || 0;
    if (category.score !== null && category.score !== undefined && weight > 0) {
      scoreWeightTotal += Number(category.score) * weight;
      weightTotal += weight;
    }
  }
  if (weightTotal <= 0) {
    return 0;
  }
  return Math.round((scoreWeightTotal / weightTotal) * 100) / 100;
}

/** Convert the score object returned by pet-fit search to the canonical display list. */
export function categoriesFromScores(scores) {
  return CATEGORY_META.map((meta) => {
    const score = scores?.[meta.key] ?? null;
    return {
      key: meta.key,
      label: meta.label,
      score,
      available: score !== null && score !== undefined,
    };
  });
}

/** Normalize a category array returned by an individual property score endpoint. */
export function normalizeCategoryList(categories) {
  const byKey = new Map((categories || []).map((category) => [category.key, category]));
  return CATEGORY_META.map((meta) => {
    const category = byKey.get(meta.key);
    const score = category?.score ?? null;
    return {
      ...category,
      key: meta.key,
      label: meta.label,
      score,
      available: category?.available ?? (score !== null && score !== undefined),
    };
  });
}

/** Keep only canonical keys when loading saved weights. */
export function toDisplayWeights(serverWeights) {
  const weights = serverWeights || {};
  return Object.fromEntries(CATEGORY_META.map(({ key }) => [key, Number(weights[key]) || 0]));
}

/** Keep only canonical keys when saving weights. */
export function toServerWeights(displayWeights) {
  const weights = displayWeights || {};
  return Object.fromEntries(
    CATEGORY_META.map(({ key }) => [
      key,
      Math.min(100, Math.max(0, Math.round(Number(weights[key]) || 0))),
    ])
  );
}

export function categoryLabel(key) {
  return META_BY_KEY[key]?.label || key;
}

export function gradeOf(total) {
  if (total === null || total === undefined) {
    return null;
  }
  if (total >= 90) return 'A';
  if (total >= 75) return 'B';
  if (total >= 60) return 'C';
  if (total >= 40) return 'D';
  return 'F';
}

export function gradeColor(grade) {
  return GRADE_COLORS[grade] || '#6c757d';
}
