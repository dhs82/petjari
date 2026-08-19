import { describe, expect, it } from 'vitest';
import { buildPropertyPayload, createEmptyPropertyDraft } from './property-form';

describe('property pet-policy payload', () => {
  it('keeps an unverified policy and safety features nullable', () => {
    const draft = createEmptyPropertyDraft();
    const payload = buildPropertyPayload(draft);

    expect(payload.petPolicy).toMatchObject({
      petAllowed: null,
      allowedPetTypes: [],
      maxPetSize: null,
      maxPetCount: null,
      extraDeposit: null,
      hasElevator: null,
      hasSafetyGate: null,
      hasNonSlipFloor: null,
      hasBalconySafety: null,
      hasPetWashStation: null,
      hasSoundproofing: null,
    });
  });

  it('clears stale restrictions when pets are explicitly not allowed', () => {
    const draft = createEmptyPropertyDraft();
    Object.assign(draft.petPolicy, {
      petAllowed: false,
      allowedPetTypes: ['DOG'],
      maxPetSize: 'LARGE',
      maxPetCount: 5,
      extraDeposit: 30,
    });

    expect(buildPropertyPayload(draft).petPolicy).toMatchObject({
      petAllowed: false,
      allowedPetTypes: [],
      maxPetSize: null,
      maxPetCount: 0,
      extraDeposit: 0,
    });
  });

  it('preserves confirmed allowed-pet restrictions', () => {
    const draft = createEmptyPropertyDraft();
    Object.assign(draft.petPolicy, {
      petAllowed: true,
      allowedPetTypes: ['DOG', 'CAT'],
      maxPetSize: 'MEDIUM',
      maxPetCount: '2',
      extraDeposit: '300000',
    });

    expect(buildPropertyPayload(draft).petPolicy).toMatchObject({
      petAllowed: true,
      allowedPetTypes: ['DOG', 'CAT'],
      maxPetSize: 'MEDIUM',
      maxPetCount: 2,
      extraDeposit: 300000,
    });
  });

  it('preserves explicitly confirmed true and false values', () => {
    const draft = createEmptyPropertyDraft();
    draft.petPolicy.hasElevator = true;
    draft.petPolicy.hasSafetyGate = false;

    expect(buildPropertyPayload(draft).petPolicy).toMatchObject({
      hasElevator: true,
      hasSafetyGate: false,
    });
  });
});
