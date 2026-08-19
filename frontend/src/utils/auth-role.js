export function resolveUserRole(user) {
  const role = user?.role || user?.roles?.[0] || 'USER';
  return role.toUpperCase().replace(/^ROLE_/, '');
}

export function canManageProperties(user) {
  if (!user) {
    return false;
  }
  const role = resolveUserRole(user);
  return role === 'USER' || role === 'AGENT' || role === 'ADMIN';
}

export function canRegisterAgentProperties(user) {
  return isAgentOrAdmin(user);
}

export function isAgentOrAdmin(user) {
  const role = resolveUserRole(user);
  return Boolean(user) && (role === 'AGENT' || role === 'ADMIN');
}

export function isAdmin(user) {
  return resolveUserRole(user) === 'ADMIN';
}
