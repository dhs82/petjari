import { mount } from '@vue/test-utils';
import { describe, expect, it } from 'vitest';
import FindPasswordPage from './FindPasswordPage.vue';

describe('FindPasswordPage', () => {
  it('does not collect identity data or expose a temporary-password flow', () => {
    const wrapper = mount(FindPasswordPage, {
      global: { stubs: { RouterLink: true } },
    });

    expect(wrapper.find('form').exists()).toBe(false);
    expect(wrapper.find('input').exists()).toBe(false);
    expect(wrapper.text()).toContain('임시 비밀번호를 표시하지 않습니다');
  });
});
