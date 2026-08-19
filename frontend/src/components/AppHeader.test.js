import { mount } from '@vue/test-utils';
import { describe, expect, it, vi } from 'vitest';
import AppHeader from './AppHeader.vue';

vi.mock('vue-router', () => ({
  useRoute: () => ({ fullPath: '/' }),
  useRouter: () => ({ push: vi.fn() }),
}));

vi.mock('../stores/auth', () => ({
  auth: {
    isAuthenticated: false,
    user: null,
    logout: vi.fn(),
    setUser: vi.fn(),
  },
}));

vi.mock('../stores/notifications', () => ({
  notifications: {
    unreadCount: 0,
    announcement: '',
  },
}));

describe('AppHeader keyboard navigation', () => {
  it('exposes the submenu from keyboard focus and closes it with Escape', async () => {
    const wrapper = mount(AppHeader, {
      global: { stubs: { RouterLink: true } },
    });
    const firstMenu = wrapper.find('.gnb-link');

    await firstMenu.trigger('focusin');
    expect(firstMenu.attributes('aria-expanded')).toBe('true');

    await wrapper.find('.gnb').trigger('keydown', { key: 'Escape' });
    expect(firstMenu.attributes('aria-expanded')).toBe('false');
  });
});
