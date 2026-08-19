import { beforeEach, describe, expect, it, vi } from 'vitest';
import router from './router';
import { auth } from './stores/auth';

describe('route ownership and admin guards', () => {
  beforeEach(async () => {
    window.scrollTo = vi.fn();
    auth.setUser(null);
    await router.replace('/');
  });

  it('allows a signed-in USER to manage their own registered properties', async () => {
    auth.setUser({ role: 'USER' });

    await router.push('/properties/manage');

    expect(router.currentRoute.value.fullPath).toBe('/properties/manage');
  });

  it('redirects a regular USER away from notice creation', async () => {
    auth.setUser({ role: 'USER' });

    await router.push('/notices/new');

    expect(router.currentRoute.value.fullPath).toBe('/');
  });

  it('keeps broker proposal creation restricted to AGENT and ADMIN', async () => {
    auth.setUser({ role: 'USER' });
    await router.push('/offers');
    expect(router.currentRoute.value.fullPath).toBe('/');

    auth.setUser({ role: 'AGENT' });
    await router.push('/offers');
    expect(router.currentRoute.value.fullPath).toBe('/offers');
  });

  it('allows an ADMIN to create notices', async () => {
    auth.setUser({ role: 'ADMIN' });

    await router.push('/notices/new');

    expect(router.currentRoute.value.fullPath).toBe('/notices/new');
  });
});
