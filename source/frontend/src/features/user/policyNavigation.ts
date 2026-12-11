/** Only known entry paths are allowed; query strings, tokens and external targets are discarded. */
export function policyReturnPath(value: unknown): string {
  const allowed = ['/', '/login', '/register', '/register/verify', '/register/setup', '/settings', '/banned']
  return typeof value === 'string' && allowed.includes(value) ? value : '/'
}
