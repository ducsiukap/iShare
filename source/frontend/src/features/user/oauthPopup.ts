import { API_BASE } from '@/shared/apiOrigin'
import { isAuthView } from '@/shared/authCoordinator'
import type { AuthView } from './types'
export type GoogleFailureData = { accountStatus?: 'DEACTIVATED'; authenticationMethod?: 'EMAIL' | 'GOOGLE'; maintenance?: true }
export type OAuthOutcome = { requestId: string } & ({ kind: 'AUTHENTICATED'; auth: AuthView } | { kind: 'SIGNUP_REQUIRED'; continuationHandle: string } | { kind: 'FAILED'; httpStatus: number; data: GoogleFailureData | null })
const object = (value: unknown): value is Record<string, unknown> => value !== null && typeof value === 'object' && !Array.isArray(value)
export function isExpectedOAuthMessage(event: Pick<MessageEvent, 'origin' | 'source' | 'data'>, popup: Window, backendOrigin: string, requestId: string): boolean {
 if (event.origin !== backendOrigin || event.source !== popup || !object(event.data) || event.data.requestId !== requestId) return false
 const data = event.data
 if (data.kind === 'AUTHENTICATED') return Object.keys(data).length === 3 && isAuthView(data.auth)
 if (data.kind === 'SIGNUP_REQUIRED') return Object.keys(data).length === 3 && typeof data.continuationHandle === 'string' && /^[A-Za-z0-9_-]{43}$/.test(data.continuationHandle)
 if (data.kind !== 'FAILED' || Object.keys(data).length !== 4 || !Number.isInteger(data.httpStatus) || Number(data.httpStatus) < 400 || Number(data.httpStatus) > 599) return false
 return data.data === null || object(data.data) && Object.entries(data.data).every(([key, value]) => key === 'accountStatus' && value === 'DEACTIVATED' || key === 'authenticationMethod' && (value === 'EMAIL' || value === 'GOOGLE') || key === 'maintenance' && value === true)
}

export type PopupOutcome = OAuthOutcome | { requestId: string; kind: 'CANCELLED' | 'TIMEOUT' | 'BLOCKED' }
export interface GooglePopupResult { outcome: PopupOutcome; browserProof: string }
const encode = (bytes: Uint8Array) => btoa(String.fromCharCode(...bytes)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '')
/** Open synchronously from the click; only a challenge/request id goes into the navigation URL. */
export function beginGooglePopup(): { result: Promise<GooglePopupResult>; cancel: () => void } {
 const requestId = crypto.randomUUID(), browserProof = encode(crypto.getRandomValues(new Uint8Array(32)))
 const origin = new URL(API_BASE).origin
 let popup: Window | null
 try { popup = window.open('about:blank', '_blank', 'popup,width=500,height=700') } catch { popup = null }
 if (!popup) return { result: Promise.resolve({ outcome: { requestId, kind: 'BLOCKED' }, browserProof }), cancel: () => undefined }
 const opened = popup
 let finish!: (outcome: PopupOutcome) => void
 const result = new Promise<GooglePopupResult>((resolve) => {
  let settled = false
  const onMessage = (event: MessageEvent) => { if (isExpectedOAuthMessage(event, opened, origin, requestId)) finish(event.data as OAuthOutcome) }
  const timeout = window.setTimeout(() => finish({ requestId, kind: 'TIMEOUT' }), 120_000)
  const closed = window.setInterval(() => { if (opened.closed) finish({ requestId, kind: 'CANCELLED' }) }, 250)
  finish = (outcome) => {
   if (settled) return
   settled = true; window.clearTimeout(timeout); window.clearInterval(closed); window.removeEventListener('message', onMessage)
   try { opened.close() } catch { /* Cross-origin cleanup cannot alter the verified outcome. */ }
   resolve({ outcome, browserProof })
  }
  window.addEventListener('message', onMessage)
  void Promise.resolve().then(() => crypto.subtle.digest('SHA-256', new TextEncoder().encode(browserProof))).then((digest) => {
   if (settled) return
   const target = new URL('/oauth2/authorization/google', origin)
   target.searchParams.set('requestId', requestId); target.searchParams.set('challenge', encode(new Uint8Array(digest)))
   opened.location.href = target.href
  }).catch(() => finish({ requestId, kind: 'BLOCKED' }))
 })
 return { result, cancel: () => finish({ requestId, kind: 'CANCELLED' }) }
}
