import { beforeEach, describe, expect, it, vi } from 'vitest';
import { apiFetch, clearAuthToken, getAuthToken, kakaoAuthorizeUrl, setAuthToken } from './api';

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

describe('apiFetch JWT auth', () => {
  beforeEach(() => {
    installLocalStorage();
    clearAuthToken();
    vi.restoreAllMocks();
  });

  it('Authorization Bearer 헤더를 추가한다', async () => {
    setAuthToken('jwt-token');
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse({ ok: true }));
    vi.stubGlobal('fetch', fetchMock);

    await apiFetch('/member');

    expect(fetchMock).toHaveBeenCalledWith(
      '/petjari/api/member',
      expect.objectContaining({
        headers: expect.objectContaining({
          Authorization: 'Bearer jwt-token',
          'Content-Type': 'application/json',
        }),
      })
    );
  });

  it('401 응답이면 저장된 토큰을 삭제한다', async () => {
    setAuthToken('expired-token');
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse({ message: '인증 실패' }, 401)));

    await expect(apiFetch('/member')).rejects.toMatchObject({ status: 401 });

    expect(getAuthToken()).toBeNull();
  });
});

describe('kakaoAuthorizeUrl', () => {
  it('redirect 파라미터를 포함한 카카오 로그인 시작 URL을 만든다', () => {
    expect(kakaoAuthorizeUrl('/properties/new')).toBe(
      '/petjari/api/auth/oauth/kakao/authorize?redirect=%2Fproperties%2Fnew'
    );
  });
});
