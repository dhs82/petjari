import { describe, expect, it } from 'vitest';
import { buildStompConnectHeaders } from './stomp-auth';

describe('buildStompConnectHeaders', () => {
  it('builds a Bearer authorization header for STOMP CONNECT', () => {
    expect(buildStompConnectHeaders('signed.jwt')).toEqual({
      Authorization: 'Bearer signed.jwt',
    });
  });

  it('returns null when a connection must not be opened', () => {
    expect(buildStompConnectHeaders(null)).toBeNull();
    expect(buildStompConnectHeaders('')).toBeNull();
  });
});
