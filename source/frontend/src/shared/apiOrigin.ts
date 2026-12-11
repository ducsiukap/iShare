/** Explicit backend origin; never derive an auth target from a server-supplied URL. */
export function resolveApiOrigin(value = import.meta.env.VITE_API_ORIGIN || 'http://localhost:8080'): string {
  const url = new URL(value)
  if (!['http:', 'https:'].includes(url.protocol) || url.username || url.password || url.pathname !== '/' || url.search || url.hash) {
    throw new Error('Invalid API origin')
  }
  return url.origin
}
export const API_ORIGIN = resolveApiOrigin()
export const API_BASE = `${API_ORIGIN}/api/v1`
