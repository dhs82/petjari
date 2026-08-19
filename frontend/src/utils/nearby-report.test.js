import { describe, expect, it } from 'vitest';
import { buildNearbyReport, petLifeFacilityTotal } from './nearby-report';

const analysis = {
  sido: '서울특별시',
  sigungu: '강남구',
  petType: 'DOG',
  dataNote: '테스트 데이터',
  districts: [
    {
      dongName: '역삼동',
      petLifeScore: 72.5,
      veterinaryCount: 6,
      walkingParkCount: 2,
      petServiceCount: 8,
      dailyConvenienceCount: 10,
      transitCount: 7,
      reasons: ['동물병원 선택지가 많음'],
      cautions: ['공원 출입 규정 확인 필요'],
    },
    {
      dongName: '개포동',
      petLifeScore: 83.2,
      veterinaryCount: 3,
      walkingParkCount: 7,
      petServiceCount: 4,
      dailyConvenienceCount: 6,
      transitCount: 5,
      reasons: ['산책 공간이 많음'],
      cautions: [],
    },
  ],
};

describe('nearby-report', () => {
  it('builds sorted metrics from pet-life analysis', () => {
    const report = buildNearbyReport(analysis);

    expect(report.title).toBe('강남구 반려생활 리포트');
    expect(report.topDistrict.dongName).toBe('개포동');
    expect(report.totalFacilities).toBe(58);
    expect(report.scoreBars.map((item) => item.label)).toEqual(['개포동', '역삼동']);
    expect(report.facilityMix.find((item) => item.key === 'veterinaryCount').count).toBe(9);
  });

  it('returns null when analysis has no districts', () => {
    expect(buildNearbyReport({ ...analysis, districts: [] })).toBeNull();
    expect(buildNearbyReport(null)).toBeNull();
  });

  it('counts only canonical pet-life facilities', () => {
    expect(petLifeFacilityTotal(analysis.districts[0])).toBe(33);
    expect(petLifeFacilityTotal({ veterinaryCount: 2, walkingParkCount: 3 })).toBe(5);
  });
});
