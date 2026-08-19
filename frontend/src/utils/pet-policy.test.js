import { describe, expect, it } from 'vitest';
import {
  PET_ALLOWED_STATUS,
  petAllowedValue,
  petPolicyFromCompatibility,
  petPolicyStatus,
} from './pet-policy';

describe('pet policy status', () => {
  it('distinguishes denied and unknown policies from confirmed allowance', () => {
    expect(petAllowedValue({ petAllowed: true })).toBe(true);
    expect(petAllowedValue({ petAllowed: false })).toBe(false);
    expect(petAllowedValue({ petAllowed: null })).toBeNull();
    expect(petAllowedValue(null)).toBeNull();
  });

  it('uses explicit user-facing labels for all three states', () => {
    expect(petPolicyStatus(false)).toMatchObject({
      key: PET_ALLOWED_STATUS.DENIED,
      label: '반려동물 동반 불가',
    });
    expect(petPolicyStatus(null)).toMatchObject({
      key: PET_ALLOWED_STATUS.UNKNOWN,
      label: '반려동물 정책 확인 필요',
    });
  });

  it('maps compatibility codes without treating unknown as allowed', () => {
    expect(petPolicyFromCompatibility('COMPATIBLE')).toEqual({ petAllowed: true });
    expect(petPolicyFromCompatibility('INCOMPATIBLE')).toEqual({ petAllowed: false });
    expect(petPolicyFromCompatibility('UNKNOWN')).toEqual({ petAllowed: null });
    expect(petPolicyFromCompatibility(null)).toEqual({ petAllowed: null });
  });
});
