import { mount } from '@vue/test-utils';
import { describe, expect, it, vi } from 'vitest';
import { setAuthToken } from '../api';
import { auth } from '../stores/auth';
import OAuthCallbackPage from './OAuthCallbackPage.vue';

const replace = vi.fn();

vi.mock('vue-router', () => ({
  useRoute: () => ({
    path: '/oauth/callback',
    hash: '#accessToken=jwt-token&tokenType=Bearer&expiresIn=3600&redirect=%2Fproperties%2Fnew',
    query: {},
  }),
  useRouter: () => ({
    replace,
  }),
}));

vi.mock('../api', () => ({
  setAuthToken: vi.fn(),
}));

vi.mock('../stores/auth', () => ({
  auth: {
    refresh: vi.fn().mockResolvedValue(undefined),
  },
}));

describe('OAuthCallbackPage', () => {
  it('stores the access token and redirects after refreshing auth state', async () => {
    const historySpy = vi.spyOn(window.history, 'replaceState');
    mount(OAuthCallbackPage);

    await vi.waitFor(() => {
      expect(setAuthToken).toHaveBeenCalledWith('jwt-token');
      expect(auth.refresh).toHaveBeenCalled();
      expect(replace).toHaveBeenCalledWith('/properties/new');
      expect(historySpy).toHaveBeenCalledWith({}, document.title, '/oauth/callback');
    });
  });
});
