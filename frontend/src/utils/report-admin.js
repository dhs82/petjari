export const REPORT_STATUS_OPTIONS = [
  { value: 'RECEIVED', label: '접수됨' },
  { value: 'REVIEWING', label: '검토중' },
  { value: 'RESOLVED', label: '처리완료' },
  { value: 'REJECTED', label: '반려' },
];

export const REPORT_TYPE_OPTIONS = [
  { value: 'FALSE_PROPERTY', label: '허위 매물' },
  { value: 'WRONG_PET_POLICY', label: '반려동물 정책 정보 오류' },
  { value: 'FRAUD', label: '사기/의심 거래' },
  { value: 'OTHER', label: '기타' },
];

export function reportStatusLabel(status) {
  return REPORT_STATUS_OPTIONS.find((option) => option.value === status)?.label || status || '-';
}

export function reportTypeLabel(type) {
  return REPORT_TYPE_OPTIONS.find((option) => option.value === type)?.label || type || '-';
}
