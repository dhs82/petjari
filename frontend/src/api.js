export const API_BASE = '/petjari/api';
export const AI_API_BASE = '/ai';
const AUTH_TOKEN_KEY = 'petjari.auth.accessToken';

function authStorage() {
  return globalThis.localStorage ?? null;
}

export function getAuthToken() {
  return authStorage()?.getItem(AUTH_TOKEN_KEY) || null;
}

export function setAuthToken(token) {
  if (!token) {
    clearAuthToken();
    return;
  }
  authStorage()?.setItem(AUTH_TOKEN_KEY, token);
}

export function clearAuthToken() {
  authStorage()?.removeItem(AUTH_TOKEN_KEY);
}

function withAuthHeader(headers = {}) {
  const nextHeaders = { ...headers };
  const token = getAuthToken();
  if (token && !nextHeaders.Authorization) {
    nextHeaders.Authorization = `Bearer ${token}`;
  }
  return nextHeaders;
}

export async function apiFetch(path, options = {}) {
  const { headers, ...restOptions } = options;
  const response = await fetch(`${API_BASE}${path}`, {
    ...restOptions,
    headers: {
      'Content-Type': 'application/json',
      ...withAuthHeader(headers),
    },
  });

  const contentType = response.headers.get('content-type') || '';
  const body = contentType.includes('application/json') ? await response.json() : null;
  if (!response.ok) {
    if (response.status === 401) {
      clearAuthToken();
    }
    const error = new Error(body?.message || `요청에 실패했습니다. (${response.status})`);
    error.status = response.status;
    error.body = body;
    throw error;
  }
  return body;
}

export async function aiFetch(path, options = {}) {
  const response = await fetch(`${AI_API_BASE}${path}`, {
    headers: {
      'Content-Type': 'application/json',
      ...(options.headers || {}),
    },
    ...options,
  });

  const contentType = response.headers.get('content-type') || '';
  const body = contentType.includes('application/json') ? await response.json() : null;
  if (!response.ok) {
    const message =
      body?.message || body?.detail || `AI 서비스 요청에 실패했습니다. (${response.status})`;
    const error = new Error(message);
    error.status = response.status;
    error.body = body;
    throw error;
  }
  return body;
}

export async function apiUpload(path, formData, options = {}) {
  const { headers, ...restOptions } = options;
  const response = await fetch(`${API_BASE}${path}`, {
    method: 'POST',
    ...restOptions,
    headers: withAuthHeader(headers),
    body: formData,
  });

  const contentType = response.headers.get('content-type') || '';
  const body = contentType.includes('application/json') ? await response.json() : null;
  if (!response.ok) {
    if (response.status === 401) {
      clearAuthToken();
    }
    const error = new Error(body?.message || `파일 업로드에 실패했습니다. (${response.status})`);
    error.status = response.status;
    error.body = body;
    throw error;
  }
  return body;
}

export function kakaoAuthorizeUrl(redirect = '') {
  const searchParams = new URLSearchParams();
  if (redirect) {
    searchParams.set('redirect', redirect);
  }
  const query = searchParams.toString();
  return `${API_BASE}/auth/oauth/kakao/authorize${query ? `?${query}` : ''}`;
}

/**
 * 매물 사진에서 가전/가구 옵션을 AI 인식한다. files 는 File 배열.
 * 응답: { options: ['REFRIGERATOR', ...], detections: [{ option, labelKo, confidence }] }
 */
export async function detectPropertyOptions(files) {
  const formData = new FormData();
  for (const file of files) {
    formData.append('files', file);
  }
  return apiUpload('/properties/detect-options', formData);
}

export function crawlNewsArticles(payload) {
  return aiFetch('/crawl-news', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function analyzeNewsPriceSignal(payload) {
  return aiFetch('/news-price-signal', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function queryString(params = {}) {
  const searchParams = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      searchParams.append(key, value);
    }
  });
  const query = searchParams.toString();
  return query ? `?${query}` : '';
}

export function regionDisplayName(interest) {
  return [interest?.sidoName, interest?.gugunName, interest?.dongName].filter(Boolean).join(' ');
}
