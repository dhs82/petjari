import { mount } from '@vue/test-utils';
import { describe, expect, it } from 'vitest';
import PetPolicyFields from './PetPolicyFields.vue';

const policy = {
  petAllowed: true,
  allowedPetTypes: ['DOG'],
  maxPetSize: 'ANY',
  maxPetCount: 1,
  extraDeposit: 0,
  hasElevator: null,
  hasSafetyGate: null,
  hasNonSlipFloor: null,
  hasBalconySafety: null,
  hasPetWashStation: null,
  hasSoundproofing: null,
  note: '',
};

describe('PetPolicyFields nullable safety facts', () => {
  it('preserves an unknown pet policy and emits all three policy states explicitly', async () => {
    const wrapper = mount(PetPolicyFields, {
      props: { modelValue: { ...policy, petAllowed: null } },
    });
    const select = wrapper.find('#pet-allowed');

    expect(select.element.value).toBe('');
    expect(select.find('option[value=""]').attributes('disabled')).toBeUndefined();

    await select.setValue('true');
    expect(wrapper.emitted('update:modelValue').at(-1)[0]).toMatchObject({ petAllowed: true });
    await select.setValue('false');
    expect(wrapper.emitted('update:modelValue').at(-1)[0]).toMatchObject({ petAllowed: false });
    await select.setValue('');
    expect(wrapper.emitted('update:modelValue').at(-1)[0]).toMatchObject({ petAllowed: null });
  });

  it('renders unknown as the default and emits explicit false without Boolean coercion', async () => {
    const wrapper = mount(PetPolicyFields, { props: { modelValue: policy } });
    const selects = wrapper.findAll('.pet-policy__safety-grid select');

    expect(selects).toHaveLength(6);
    expect(selects.every((select) => select.element.value === '')).toBe(true);

    await wrapper.find('#pet-policy-hasSafetyGate').setValue('false');
    expect(wrapper.emitted('update:modelValue').at(-1)[0]).toMatchObject({ hasSafetyGate: false });
  });

  it('emits null when a safety fact is reset to confirmation needed', async () => {
    const wrapper = mount(PetPolicyFields, {
      props: { modelValue: { ...policy, hasElevator: true } },
    });

    await wrapper.find('#pet-policy-hasElevator').setValue('');
    expect(wrapper.emitted('update:modelValue').at(-1)[0]).toMatchObject({ hasElevator: null });
  });

  it('matches the backend 500-character policy note limit', () => {
    const wrapper = mount(PetPolicyFields, { props: { modelValue: policy } });

    expect(wrapper.find('#pet-policy-note').attributes('maxlength')).toBe('500');
  });
});
