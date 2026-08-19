import { mount } from '@vue/test-utils';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { apiFetch } from '../api';
import SignupPage from './SignupPage.vue';

const push = vi.fn();

vi.mock('vue-router', () => ({
  useRouter: () => ({ push }),
}));

vi.mock('../api', () => ({
  apiFetch: vi.fn(),
}));

describe('SignupPage public role boundary', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    apiFetch.mockResolvedValue({ message: '회원가입이 완료되었습니다.' });
  });

  it('does not offer role escalation and always submits USER', async () => {
    const wrapper = mount(SignupPage, {
      global: { stubs: { RouterLink: true } },
    });

    expect(wrapper.find('#signup-role').exists()).toBe(false);
    await wrapper.find('#signup-email').setValue('pet@example.com');
    await wrapper.find('#signup-name').setValue('반려인');
    await wrapper.find('#signup-password').setValue('pet12345');
    await wrapper.find('#signup-phone').setValue('01012345678');
    await wrapper.find('form').trigger('submit');

    await vi.waitFor(() => expect(apiFetch).toHaveBeenCalledOnce());
    const [, options] = apiFetch.mock.calls[0];
    expect(JSON.parse(options.body)).toMatchObject({ role: 'USER' });
    expect(push).toHaveBeenCalledWith('/login');
  });

  it('rejects passwords shorter than eight characters before calling the API', async () => {
    const wrapper = mount(SignupPage, {
      global: { stubs: { RouterLink: true } },
    });

    await wrapper.find('#signup-email').setValue('pet@example.com');
    await wrapper.find('#signup-name').setValue('반려인');
    await wrapper.find('#signup-password').setValue('pet1234');
    await wrapper.find('#signup-phone').setValue('01012345678');
    await wrapper.find('form').trigger('submit');

    expect(apiFetch).not.toHaveBeenCalled();
    expect(wrapper.text()).toContain('영문과 숫자를 조합해 8자 이상');
  });
});
