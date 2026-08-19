import { describe, expect, it } from 'vitest';
import {
  canManageProperties,
  canRegisterAgentProperties,
  isAdmin,
  isAgentOrAdmin,
} from './auth-role';

describe('property role boundaries', () => {
  it('lets every signed-in owner manage only the properties authorized by the mine API', () => {
    expect(canManageProperties({ role: 'USER' })).toBe(true);
    expect(canManageProperties({ role: 'AGENT' })).toBe(true);
    expect(canManageProperties({ roles: ['ADMIN'] })).toBe(true);
    expect(canManageProperties(null)).toBe(false);
  });

  it('keeps BY_AGENT registration restricted to agents and admins', () => {
    expect(canRegisterAgentProperties({ role: 'USER' })).toBe(false);
    expect(canRegisterAgentProperties({ role: 'AGENT' })).toBe(true);
    expect(canRegisterAgentProperties({ role: 'ADMIN' })).toBe(true);
    expect(canRegisterAgentProperties(null)).toBe(false);
  });

  it('matches the backend broker-offer role boundary', () => {
    expect(isAgentOrAdmin({ role: 'USER' })).toBe(false);
    expect(isAgentOrAdmin({ role: 'AGENT' })).toBe(true);
    expect(isAgentOrAdmin({ roles: ['ROLE_ADMIN'] })).toBe(true);
  });

  it('keeps admin-only operations restricted to admins', () => {
    expect(isAdmin({ role: 'USER' })).toBe(false);
    expect(isAdmin({ role: 'ADMIN' })).toBe(true);
  });
});
