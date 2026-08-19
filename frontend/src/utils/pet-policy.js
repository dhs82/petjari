export const PET_ALLOWED_STATUS = {
  ALLOWED: 'allowed',
  DENIED: 'denied',
  UNKNOWN: 'unknown',
};

export const PET_POLICY_COMPATIBILITY = {
  COMPATIBLE: 'COMPATIBLE',
  INCOMPATIBLE: 'INCOMPATIBLE',
  UNKNOWN: 'UNKNOWN',
};

/** Convert the score/search contract's compatibility code to the policy shape used by the UI. */
export function petPolicyFromCompatibility(compatibility) {
  const code = String(compatibility || '').toUpperCase();
  if (code === PET_POLICY_COMPATIBILITY.COMPATIBLE) {
    return { petAllowed: true };
  }
  if (code === PET_POLICY_COMPATIBILITY.INCOMPATIBLE) {
    return { petAllowed: false };
  }
  return { petAllowed: null };
}

export function petAllowedValue(policyOrValue) {
  const value =
    policyOrValue && typeof policyOrValue === 'object' ? policyOrValue.petAllowed : policyOrValue;
  if (value === true) return true;
  if (value === false) return false;
  return null;
}

export function petPolicyStatus(policyOrValue) {
  const value = petAllowedValue(policyOrValue);
  if (value === true) {
    return {
      key: PET_ALLOWED_STATUS.ALLOWED,
      label: '반려동물 동반 가능',
      description: '등록된 허용 범위가 있습니다. 세부 조건은 계약 전에 다시 확인하세요.',
    };
  }
  if (value === false) {
    return {
      key: PET_ALLOWED_STATUS.DENIED,
      label: '반려동물 동반 불가',
      description: '현재 등록된 정책상 반려동물과 함께 거주할 수 없습니다.',
    };
  }
  return {
    key: PET_ALLOWED_STATUS.UNKNOWN,
    label: '반려동물 정책 확인 필요',
    description: '허용 여부가 확인되지 않았습니다. 중개사 또는 임대인에게 문의하세요.',
  };
}

export function petTypeLabels(types) {
  const labels = { DOG: '강아지', CAT: '고양이', OTHER: '그 외 반려동물' };
  return (types || []).map((type) => labels[type] || type);
}

export function petSizeLabel(size) {
  return (
    {
      ANY: '크기 제한 없음',
      SMALL: '소형까지',
      MEDIUM: '중형까지',
      LARGE: '대형까지',
    }[size] || '크기 조건 확인 필요'
  );
}
