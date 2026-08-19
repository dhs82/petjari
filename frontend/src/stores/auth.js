import { reactive, readonly } from 'vue';
import { apiFetch, clearAuthToken, setAuthToken } from '../api';

const state = reactive({
  user: null,
  ready: false,
});

export const auth = {
  get user() {
    return state.user;
  },
  get isAuthenticated() {
    return Boolean(state.user);
  },
  get ready() {
    return state.ready;
  },
  async refresh() {
    try {
      const payload = await apiFetch('/auth/me');
      state.user = payload.authenticated ? payload.user : null;
      if (!payload.authenticated) {
        clearAuthToken();
      }
    } finally {
      state.ready = true;
    }
  },
  async login(credentials) {
    const payload = await apiFetch('/auth/login', {
      method: 'POST',
      body: JSON.stringify(credentials),
    });
    setAuthToken(payload.accessToken);
    state.user = payload.user;
    return payload;
  },
  async logout() {
    try {
      return await apiFetch('/auth/logout', { method: 'POST' });
    } finally {
      clearAuthToken();
      state.user = null;
    }
  },
  setUser(user) {
    state.user = user;
    if (!user) {
      clearAuthToken();
    }
  },
  state: readonly(state),
};
