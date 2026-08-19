export function buildStompConnectHeaders(token) {
  return token ? { Authorization: `Bearer ${token}` } : null;
}
