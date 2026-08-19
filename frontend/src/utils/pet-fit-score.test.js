import { describe, expect, it } from 'vitest';
import {
  CATEGORY_META,
  categoriesFromScores,
  computePersonalTotal,
  gradeOf,
  normalizeCategoryList,
  toDisplayWeights,
  toServerWeights,
} from './pet-fit-score';

describe('computePersonalTotal', () => {
  it('정보 없는 항목은 가중 평균에서 제외하고 남은 항목으로 재정규화한다', () => {
    const categories = [
      { key: 'access', score: 100 },
      { key: 'petMobilitySafety', score: null },
      { key: 'veterinary', score: 100 },
      { key: 'walkingParks', score: 0 },
    ];
    const weights = { access: 15, petMobilitySafety: 20, veterinary: 20, walkingParks: 15 };
    expect(computePersonalTotal(categories, weights)).toBe(70);
  });

  it('가중치가 0인 항목은 영향을 주지 않는다', () => {
    const categories = [
      { key: 'access', score: 0 },
      { key: 'petMobilitySafety', score: 100 },
    ];
    expect(computePersonalTotal(categories, { access: 0, petMobilitySafety: 20 })).toBe(100);
  });

  it('유효한 항목이나 양수 가중치가 없으면 서버와 동일하게 0을 반환한다', () => {
    expect(computePersonalTotal([{ key: 'access', score: null }], { access: 15 })).toBe(0);
    expect(computePersonalTotal([{ key: 'access', score: 80 }], { access: 0 })).toBe(0);
  });
});

describe('pet-fit category normalization', () => {
  const canonicalKeys = [
    'access',
    'petMobilitySafety',
    'veterinary',
    'walkingParks',
    'dailyConvenience',
    'petServices',
    'transit',
  ];

  it('검색 점수 객체를 7개 정본 항목 순서로 만든다', () => {
    const result = categoriesFromScores({ access: 80, veterinary: 90 });
    expect(result.map((category) => category.key)).toEqual(canonicalKeys);
    expect(result.find((category) => category.key === 'veterinary')).toMatchObject({
      label: '동물병원 접근성',
      score: 90,
      available: true,
    });
    expect(result.find((category) => category.key === 'petServices').available).toBe(false);
  });

  it('상세 점수 배열의 서버 라벨을 정본 반려생활 라벨로 정규화한다', () => {
    const result = normalizeCategoryList([
      { key: 'walkingParks', label: 'legacy label', score: 75, available: true },
    ]);
    expect(result).toHaveLength(7);
    expect(result.find((category) => category.key === 'walkingParks')).toMatchObject({
      label: '산책로·공원',
      score: 75,
      available: true,
    });
  });

  it('카테고리 메타데이터에 중복 키가 없다', () => {
    expect(new Set(CATEGORY_META.map(({ key }) => key)).size).toBe(7);
  });
});

describe('weight contract', () => {
  const weights = {
    access: 15,
    petMobilitySafety: 20,
    veterinary: 20,
    walkingParks: 15,
    dailyConvenience: 10,
    petServices: 10,
    transit: 10,
  };

  it('서버 가중치를 정본 7개 키로 읽는다', () => {
    expect(toDisplayWeights(weights)).toEqual(weights);
  });

  it('가중치를 서버와 동일하게 0..100 정수로 정규화해 저장한다', () => {
    expect(
      toServerWeights({ ...weights, access: -4, veterinary: 12.6, walkingParks: 180 })
    ).toMatchObject({
      access: 0,
      veterinary: 13,
      walkingParks: 100,
    });
  });
});

describe('gradeOf', () => {
  it('등급 경계를 동일하게 유지한다', () => {
    expect(gradeOf(90)).toBe('A');
    expect(gradeOf(75)).toBe('B');
    expect(gradeOf(60)).toBe('C');
    expect(gradeOf(40)).toBe('D');
    expect(gradeOf(39.99)).toBe('F');
    expect(gradeOf(null)).toBeNull();
  });
});
