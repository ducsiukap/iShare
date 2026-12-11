import { useSyncExternalStore } from 'react'
import { authCoordinator } from './authCoordinator'
import { rawRequest, TransportError } from './api'
import type { AuthView, SessionSnapshot, SessionUser } from './authTypes'
export type { SessionUser } from './authTypes'
export type SystemRole = SessionUser['role']
export type AuthResponse = AuthView
export type { SessionState } from './authCoordinator'

export const getSession = authCoordinator.getSession
export const getToken = authCoordinator.getToken
export const refreshOnce = authCoordinator.refreshOnce
export const bootstrapSession = authCoordinator.bootstrapSession
export const captureGeneration = authCoordinator.captureGeneration
export const invalidateGeneration = authCoordinator.invalidateGeneration
export const applyNewAuthIfGeneration = authCoordinator.applyNewAuthIfGeneration
export const mergeIfEpoch = authCoordinator.mergeIfEpoch
export const clearIfEpoch = authCoordinator.clearIfEpoch
export const logout = authCoordinator.logout
export async function clearSession() {
  const epoch = getSession().epoch
  if (epoch) return clearIfEpoch(epoch)
  invalidateGeneration()
  return 'superseded' as const
}
/** New-session installation always shares the rotation lock, including popup/reset callers. */
export async function acceptAuthResponse(auth: AuthView, generation: number): Promise<boolean> {
  return applyNewAuthIfGeneration(auth, generation)
}
export async function login(email: string, password: string): Promise<AuthView> {
  if (!navigator.locks) throw new TransportError('AUTH_COORDINATION_UNAVAILABLE')
  const generation = captureGeneration()
  const auth = await rawRequest<AuthView>('/auth/login', { method: 'POST', expectedStatus: 200, body: { email, password, device: navigator.userAgent }, signal: AbortSignal.timeout(10_000) })
  if (!(await acceptAuthResponse(auth, generation))) throw new TransportError('SESSION_SUPERSEDED')
  return auth
}
/** Owner responses must supply both identity and access, scoped to the request's captured epoch. */
export function updateSessionSnapshot(snapshot: SessionSnapshot, epoch: string) { return mergeIfEpoch(snapshot, epoch) }
const ROLE_RANK: Record<SystemRole, number> = { USER: 0, MODERATOR: 1, ADMIN: 2 }
export function hasRole(role: SystemRole | undefined, required: SystemRole): boolean {
  return role !== undefined && ROLE_RANK[role] >= ROLE_RANK[required]
}
export function useSession() {
  const snapshot = useSyncExternalStore(authCoordinator.subscribe, getSession)
  return { ...snapshot, role: snapshot.user?.role }
}
