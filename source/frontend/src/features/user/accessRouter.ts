import type { AccessView } from './types'
/** URLSearchParams already decodes the query once. Reject any remaining encoding,
 * backslash or control, then require a same-origin absolute path; never decode again. */
export function sanitizeNext(raw: string | null): string {
 if (!raw || !raw.startsWith('/') || raw.startsWith('//') || raw.includes('%') || raw.includes('\\') || [...raw].some((char) => char.charCodeAt(0) <= 32 || char.charCodeAt(0) === 127)) return '/'
 try {
  const url = new URL(raw, 'https://local.invalid')
  if (url.origin !== 'https://local.invalid' || /^\/(login|register|verify-email|forgot-password|reset-password|reactivate|banned)(\/|$)/i.test(url.pathname)) return '/'
  return url.pathname + url.search + url.hash
 } catch { return '/' }
}
export function accessDestination(destination: AccessView['destination'], next: string | null = null): string {
 switch (destination) {
  case 'APP': return sanitizeNext(next)
  case 'VERIFY_EMAIL': return '/register/verify'
  case 'SETUP': return '/register/setup'
  case 'BANNED': return '/banned'
  default: return '/'
 }
}
