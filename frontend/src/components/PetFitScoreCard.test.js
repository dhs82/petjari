import { mount } from '@vue/test-utils';
import { describe, expect, it } from 'vitest';
import PetFitScoreCard from './PetFitScoreCard.vue';
import { DEFAULT_WEIGHTS } from '../utils/pet-fit-score';

const positiveScore = {
  calculated: true,
  categories: [
    { key: 'access', score: 95, available: true },
    { key: 'petMobilitySafety', score: 90, available: true },
    { key: 'veterinary', score: 85, available: true },
    { key: 'walkingParks', score: 90, available: true },
    { key: 'dailyConvenience', score: 80, available: true },
    { key: 'petServices', score: 80, available: true },
    { key: 'transit', score: 80, available: true },
  ],
};

function render(petPolicy) {
  return mount(PetFitScoreCard, {
    props: { score: positiveScore, weights: DEFAULT_WEIGHTS, petPolicy },
  });
}

describe('PetFitScoreCard pet-policy invariant', () => {
  it('never presents a positive score for a denied property', () => {
    const wrapper = render({ petAllowed: false });

    expect(wrapper.text()).toContain('반려동물 동반 불가');
    expect(wrapper.find('.score-card__total').exists()).toBe(false);
    expect(wrapper.find('.score-card__list').exists()).toBe(false);
  });

  it('treats a missing policy as confirmation needed, not allowed', () => {
    const wrapper = render(null);

    expect(wrapper.text()).toContain('반려동물 정책 확인 필요');
    expect(wrapper.find('.score-card__total').exists()).toBe(false);
  });

  it('shows the score only for an explicitly allowed property', () => {
    const wrapper = render({ petAllowed: true });

    expect(wrapper.find('.score-card__total').exists()).toBe(true);
    expect(wrapper.find('.score-card__list').exists()).toBe(true);
  });

  it('uses the score compatibility code when a separate policy is unavailable', () => {
    const wrapper = mount(PetFitScoreCard, {
      props: {
        score: { ...positiveScore, policyCompatibility: 'INCOMPATIBLE' },
        weights: DEFAULT_WEIGHTS,
      },
    });

    expect(wrapper.text()).toContain('반려동물 동반 불가');
    expect(wrapper.find('.score-card__total').exists()).toBe(false);
  });

  it('does not override an explicit unknown policy with a stale compatible score', () => {
    const wrapper = mount(PetFitScoreCard, {
      props: {
        score: { ...positiveScore, policyCompatibility: 'COMPATIBLE' },
        weights: DEFAULT_WEIGHTS,
        petPolicy: { petAllowed: null },
      },
    });

    expect(wrapper.text()).toContain('반려동물 정책 확인 필요');
    expect(wrapper.find('.score-card__total').exists()).toBe(false);
  });
});
