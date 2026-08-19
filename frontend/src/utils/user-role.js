export const USER_ROLE_OPTIONS = [
  { value: 'USER', label: '반려인' },
  { value: 'AGENT', label: '중개사' },
  { value: 'ADMIN', label: '관리자' },
];

export function userRoleLabel(role) {
  return USER_ROLE_OPTIONS.find((option) => option.value === role)?.label || role || '-';
}
