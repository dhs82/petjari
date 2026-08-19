const FACILITY_DEFINITIONS = [
  { key: 'veterinaryCount', label: '동물병원', color: '#2f7d5c' },
  { key: 'walkingParkCount', label: '산책 공간', color: '#67a96b' },
  { key: 'petServiceCount', label: '펫 서비스', color: '#e28b57' },
  { key: 'dailyConvenienceCount', label: '생활 편의', color: '#d9b54a' },
  { key: 'transitCount', label: '대중교통', color: '#6875a8' },
];

export function buildNearbyReport(analysis) {
  const districts = normalizeDistricts(analysis?.districts);
  if (!analysis || districts.length === 0) {
    return null;
  }

  const topDistrict = districts[0];
  const facilityMix = FACILITY_DEFINITIONS.map((definition) => ({
    ...definition,
    count: sum(districts, definition.key),
  })).filter((item) => item.count > 0);

  return {
    title: `${analysis.sigungu || '선택 지역'} 반려생활 리포트`,
    regionLabel: [analysis.sido, analysis.sigungu].filter(Boolean).join(' '),
    petType: analysis.petType || '반려동물',
    dataNote: analysis.dataNote || '',
    topDistrict,
    districts,
    facilityMix,
    totalFacilities: facilityMix.reduce((total, item) => total + item.count, 0),
    averageScore: average(districts.map((district) => district.petLifeScore)),
    scoreBars: buildScoreBars(districts),
    summaryCards: buildSummaryCards(districts, topDistrict),
  };
}

export function petLifeFacilityTotal(district) {
  return FACILITY_DEFINITIONS.reduce(
    (total, definition) => total + toNumber(district?.[definition.key]),
    0
  );
}

function normalizeDistricts(districts) {
  return Array.isArray(districts)
    ? districts
        .map((district) => ({
          ...district,
          petLifeScore: toNumber(district.petLifeScore),
          veterinaryCount: toNumber(district.veterinaryCount),
          walkingParkCount: toNumber(district.walkingParkCount),
          petServiceCount: toNumber(district.petServiceCount),
          dailyConvenienceCount: toNumber(district.dailyConvenienceCount),
          transitCount: toNumber(district.transitCount),
          totalFacilities: petLifeFacilityTotal(district),
          reasons: Array.isArray(district.reasons) ? district.reasons : [],
          cautions: Array.isArray(district.cautions) ? district.cautions : [],
        }))
        .sort((a, b) => b.petLifeScore - a.petLifeScore)
    : [];
}

function buildSummaryCards(districts, topDistrict) {
  const mostVeterinary = maxBy(districts, 'veterinaryCount');
  const mostWalking = maxBy(districts, 'walkingParkCount');
  const mostServices = maxBy(districts, 'petServiceCount');

  return [
    {
      label: '최고 반려생활 점수',
      value: topDistrict.petLifeScore.toFixed(1),
      unit: '점',
      caption: `${topDistrict.dongName} 기준`,
    },
    {
      label: '동물병원 선택지',
      value: mostVeterinary.veterinaryCount,
      unit: '곳',
      caption: `${mostVeterinary.dongName} 최다`,
    },
    {
      label: '산책 공간 선택지',
      value: mostWalking.walkingParkCount,
      unit: '곳',
      caption: `${mostWalking.dongName} 최다`,
    },
    {
      label: '펫 서비스 선택지',
      value: mostServices.petServiceCount,
      unit: '곳',
      caption: `${mostServices.dongName} 최다`,
    },
  ];
}

function buildScoreBars(districts) {
  const max = Math.max(1, ...districts.map((district) => district.petLifeScore));
  return districts.map((district) => ({
    label: district.dongName,
    value: district.petLifeScore,
    ratio: ratio(district.petLifeScore, max),
  }));
}

function maxBy(items, key) {
  return [...items].sort((a, b) => toNumber(b[key]) - toNumber(a[key]))[0];
}

function sum(items, key) {
  return items.reduce((total, item) => total + toNumber(item[key]), 0);
}

function average(values) {
  return values.reduce((total, value) => total + toNumber(value), 0) / values.length;
}

function ratio(value, max) {
  return Math.max(0, Math.min(100, (toNumber(value) / max) * 100));
}

function toNumber(value) {
  const number = Number(value);
  return Number.isFinite(number) ? number : 0;
}
