import { beforeEach, describe, expect, it, vi } from 'vitest';
import { clearAuthToken, getAuthToken, setAuthToken } from '../api';
import { auth } from './auth';

function installLocalStorage() {
  const store = new Map();
  Object.defineProperty(globalThis, 'localStorage', {
    configurable: true,
    value: {
      getItem: (key) => store.get(key) ?? null,
      setItem: (key, value) => store.set(key, String(value)),
      removeItem: (key) => store.delete(key),
      clear: () => store.clear(),
    },
  });
}

function jsonResponse(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'content-type': 'application/json' },
  });
}

describe('auth store JWT state', () => {
  beforeEach(() => {
    installLocalStorage();
    clearAuthToken();
    auth.setUser(null);
    vi.restoreAllMocks();
  });

  it('login stores the issued JWT access token', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        jsonResponse({
          accessToken: 'login-token',
          tokenType: 'Bearer',
          expiresIn: 3600,
          user: { id: 'user@example.com', name: '회원', roles: ['USER'] },
        })
      )
    );

    await auth.login({ email: 'user@example.com', password: 'pass1234' });

    expect(getAuthToken()).toBe('login-token');
    expect(auth.user.id).toBe('user@example.com');
  });

  it('logout clears the stored JWT access token', async () => {
    setAuthToken('logout-token');
    auth.setUser({ id: 'user@example.com', name: '회원', roles: ['USER'] });
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse({ message: 'ok' })));

    await auth.logout();

    expect(getAuthToken()).toBeNull();
    expect(auth.user).toBeNull();
  });

  it('refresh clears a token when the server says unauthenticated', async () => {
    setAuthToken('invalid-token');
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(jsonResponse({ authenticated: false, user: null }))
    );

    await auth.refresh();

    expect(getAuthToken()).toBeNull();
    expect(auth.user).toBeNull();
  });

  it('clears the stored token when local account state is cleared', () => {
    setAuthToken('withdrawn-account-token');
    auth.setUser({ id: 'user@example.com', name: '회원', roles: ['USER'] });

    auth.setUser(null);

    expect(getAuthToken()).toBeNull();
    expect(auth.user).toBeNull();
  });
});
