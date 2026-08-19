import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const { activateMock, clientMock, deactivateMock, getAuthTokenMock } = vi.hoisted(() => {
  const activate = vi.fn();
  const deactivate = vi.fn();
  return {
    activateMock: activate,
    deactivateMock: deactivate,
    getAuthTokenMock: vi.fn(),
    clientMock: vi.fn(function MockStompClient() {
      return { activate, deactivate, subscribe: vi.fn() };
    }),
  };
});

vi.mock('@stomp/stompjs', () => ({ Client: clientMock }));
vi.mock('../api', () => ({
  apiFetch: vi.fn(() => Promise.resolve({ notifications: [], unreadCount: 0 })),
  getAuthToken: getAuthTokenMock,
}));
vi.mock('../router', () => ({ default: { push: vi.fn() } }));
vi.mock('./floatingChat', () => ({
  floatingChat: { isViewing: vi.fn(() => false), openSeller: vi.fn() },
}));

import { notifications } from './notifications';

describe('notification STOMP authentication', () => {
  beforeEach(() => {
    notifications.disconnect();
    clientMock.mockClear();
    activateMock.mockClear();
    deactivateMock.mockClear();
    getAuthTokenMock.mockReset();
  });

  afterEach(() => notifications.disconnect());

  it('does not open a connection without an access token', () => {
    getAuthTokenMock.mockReturnValue(null);
    notifications.init(42);

    expect(clientMock).not.toHaveBeenCalled();
    expect(activateMock).not.toHaveBeenCalled();
  });

  it('sends the JWT in the STOMP CONNECT native headers', () => {
    getAuthTokenMock.mockReturnValue('signed.jwt');
    notifications.init(42);

    expect(clientMock).toHaveBeenCalledWith(
      expect.objectContaining({
        connectHeaders: { Authorization: 'Bearer signed.jwt' },
      })
    );
    expect(activateMock).toHaveBeenCalledOnce();
  });
});
