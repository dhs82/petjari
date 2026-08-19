import { mount } from '@vue/test-utils';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { apiFetch } from '../api';
import PressPage from './PressPage.vue';

vi.mock('../api', () => ({
  apiFetch: vi.fn(),
  queryString: ({ q }) => (q ? `?q=${encodeURIComponent(q)}` : ''),
}));

const RouterLinkStub = {
  props: ['to'],
  template: '<a :href="to"><slot /></a>',
};

describe('PressPage loading countdown', () => {
  afterEach(() => {
    vi.clearAllMocks();
    vi.useRealTimers();
  });

  it('shows remaining seconds while news is loading', async () => {
    vi.useFakeTimers();
    apiFetch.mockReturnValue(new Promise(() => {}));

    const wrapper = mount(PressPage, {
      global: {
        stubs: {
          RouterLink: RouterLinkStub,
        },
      },
    });

    await wrapper.vm.$nextTick();

    expect(wrapper.text()).toContain('뉴스를 가져오는 중입니다.');
    expect(wrapper.text()).toContain('약 25초 남음');

    await vi.advanceTimersByTimeAsync(5000);

    expect(wrapper.text()).toContain('약 20초 남음');

    wrapper.unmount();
  });
});
