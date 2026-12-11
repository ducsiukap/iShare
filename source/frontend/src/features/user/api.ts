import { apiFetch, rawRequest, TransportError } from '@/shared/api'
import { login, acceptAuthResponse } from '@/shared/auth'
import { isPolicyView, type AccessView, type AuthView, type PolicyView, type SessionSnapshot, type RegistrationView, type RegisterRequest, type VerificationView, type SetupRequest } from './types'

export const loginWithPassword = login
export const getMe = (signal?: AbortSignal) => apiFetch<SessionSnapshot>('/me', { signal })
/** Reset/reactivation/verification callers capture generation BEFORE starting their request. */
export const installNewSession = (auth: AuthView, capturedGeneration: number) => acceptAuthResponse(auth, capturedGeneration)

/** Public read omits even an optional stale Bearer. Read/scroll never implies consent. */
export async function getCurrentPolicy(signal?: AbortSignal): Promise<PolicyView> {
  const view = await apiFetch<unknown>('/policy/current', { auth: 'none', refresh: 'never', signal })
  if (!isPolicyView(view)) throw new TransportError('INVALID_POLICY_VIEW')
  return view
}
export async function acceptCurrentPolicy(policyVersionId: number): Promise<AccessView> {
  return apiFetch<AccessView>('/me/policy-consent', { method: 'POST', body: { policyVersionId }, signal: AbortSignal.timeout(10_000) })
}
export const registerEmail = (request: RegisterRequest) => apiFetch<RegistrationView>('/auth/register', { method: 'POST', body: request, auth: 'none', signal: AbortSignal.timeout(10_000) })
export const verifyEmailProof = (token: string) => apiFetch<AuthView>('/auth/verify-email', { method: 'POST', body: { token, device: navigator.userAgent }, auth: 'none', signal: AbortSignal.timeout(10_000) })
export const resendVerification = () => apiFetch<VerificationView>('/auth/register/resend', { method: 'POST', signal: AbortSignal.timeout(10_000) })
export const getVerificationStatus = (signal?: AbortSignal) => apiFetch<VerificationView>('/me/verification', { signal })
export const completeAccountSetup = (request: SetupRequest) => apiFetch<SessionSnapshot>('/me/setup', { method: 'PUT', body: request, signal: AbortSignal.timeout(10_000) })

export interface GoogleSignupRequest { continuationHandle: string; policyVersionId: number; policyAccepted: boolean; device: string }
/** The opener proof is explicit, memory-only and never an ambient authentication cookie. */
export const registerGoogle = (request: GoogleSignupRequest, browserProof: string) => rawRequest<AuthView>('/auth/register/google', { method: 'POST', expectedStatus: 200, body: request, oauthProof: browserProof, signal: AbortSignal.timeout(10_000) })

export interface SettingsPasswordView { email: string; hasPassword: boolean; hasGoogle: boolean }
export interface ChangePasswordRequest { oldPassword: string; newPassword: string; repeatPassword: string }
export async function getPasswordSettings(signal?: AbortSignal): Promise<SettingsPasswordView> {
  const view = await apiFetch<SettingsPasswordView>('/me/settings', { signal })
  if (!view || typeof view.email !== 'string' || typeof view.hasPassword !== 'boolean' || typeof view.hasGoogle !== 'boolean') throw new TransportError('INVALID_SETTINGS_VIEW')
  return view
}
export async function changePassword(request: ChangePasswordRequest): Promise<void> {
  const view = await apiFetch<{ changed: boolean }>('/me/password', { method: 'PUT', body: request, refresh: 'never', signal: AbortSignal.timeout(10_000) })
  if (view?.changed !== true) throw new TransportError('INVALID_PASSWORD_CHANGE_VIEW')
}

export interface ResetRequestView { next: 'CHECK_EMAIL' | 'USE_GOOGLE' | 'REACTIVATE' }
export async function requestPasswordReset(email: string): Promise<ResetRequestView> {
  const view = await rawRequest<ResetRequestView>('/auth/password/forgot', { method: 'POST', expectedStatus: 200, body: { email }, signal: AbortSignal.timeout(10_000) })
  if (!view || !['CHECK_EMAIL', 'USE_GOOGLE', 'REACTIVATE'].includes(view.next)) throw new TransportError('INVALID_RESET_REQUEST_VIEW')
  return view
}
export async function resetPassword(token: string, newPassword: string, repeatPassword: string): Promise<AuthView> {
  const view = await rawRequest<{ auth: AuthView }>('/auth/password/reset', { method: 'POST', expectedStatus: 200, body: { token, newPassword, repeatPassword, device: navigator.userAgent }, signal: AbortSignal.timeout(10_000) })
  if (!view?.auth) throw new TransportError('INVALID_RESET_VIEW')
  return view.auth
}

export interface CodeRequestView { next: 'CHECK_EMAIL'; nextResendAt: string; serverNow: string }
export async function requestReactivationCode(email: string): Promise<CodeRequestView> {
  const view = await rawRequest<CodeRequestView>('/auth/reactivate/request', { method: 'POST', expectedStatus: 200, body: { email }, signal: AbortSignal.timeout(10_000) })
  if (view?.next !== 'CHECK_EMAIL' || !Number.isFinite(Date.parse(view.nextResendAt)) || !Number.isFinite(Date.parse(view.serverNow))) throw new TransportError('INVALID_CODE_REQUEST_VIEW')
  return view
}
export async function confirmReactivation(email: string, code: string): Promise<AuthView> {
  const view = await rawRequest<{ result: string; auth: AuthView }>('/auth/reactivate', { method: 'POST', expectedStatus: 200, body: { email, code, device: navigator.userAgent }, signal: AbortSignal.timeout(10_000) })
  if (view?.result !== 'ACTIVE' || !view.auth) throw new TransportError('INVALID_REACTIVATION_VIEW')
  return view.auth
}

export interface ProfileView {
  id: number; username: string; displayName: string | null; avatarUrl: string | null; bio: string | null; gradeLevel: import('./types').GradeLevel | null
  joinedAt: string; points: number; badges: { id: number; name: string; earnedAt: string }[]
  weeklyTitle: { name: string; closedWeekId: string } | null; followers: number; following: number
  isOwner: boolean; isBanned: boolean; canMessage: boolean; tabs: ('posts' | 'bookmark' | 'deleted')[]
}
export async function getPublicProfile(username: string, signal?: AbortSignal): Promise<ProfileView> {
  const view = await apiFetch<ProfileView>(`/users/by-username/${encodeURIComponent(username)}`, { signal })
  if (!view || !Number.isSafeInteger(view.id) || typeof view.username !== 'string' || !Array.isArray(view.badges)
    || typeof view.isOwner !== 'boolean' || typeof view.isBanned !== 'boolean' || typeof view.canMessage !== 'boolean'
    || !Array.isArray(view.tabs) || view.tabs.some((tab) => !['posts', ...(view.isOwner ? ['bookmark', 'deleted'] : [])].includes(tab))) throw new TransportError('INVALID_PROFILE_VIEW')
  return view
}

export interface EditProfileView { username: string; displayName: string; bio: string; gradeLevel: import('./types').GradeLevel | null; avatarUrl: string | null }
export type ProfilePatch = Partial<Pick<EditProfileView, 'username' | 'displayName' | 'bio' | 'gradeLevel'>>
export const getEditProfile = (signal?: AbortSignal) => apiFetch<EditProfileView>('/me/profile', { signal })
export async function updateProfile(patch: ProfilePatch): Promise<{ profile: EditProfileView; canonicalProfilePath: string }> {
  const result = await apiFetch<{ profile: EditProfileView; canonicalProfilePath: string }>('/me/profile', { method: 'PATCH', body: patch, refresh: 'never', signal: AbortSignal.timeout(10_000) })
  if (!result?.profile || !/^[A-Za-z0-9_]{3,20}$/.test(result.profile.username) || result.canonicalProfilePath !== `/u/${result.profile.username}`) throw new TransportError('INVALID_PROFILE_EDIT_RESULT')
  return result
}

export interface AvatarChangeView { avatarUrl: string; oldAssetCleanup: 'DONE' | 'NOT_NEEDED' | 'PENDING' }
export async function changeAvatar(file: File): Promise<AvatarChangeView> {
  const body = new FormData(); body.append('file', file)
  const view = await apiFetch<AvatarChangeView>('/me/avatar', { method: 'PUT', body, refresh: 'never', signal: AbortSignal.timeout(30_000) })
  if (!view || typeof view.avatarUrl !== 'string' || !['DONE', 'NOT_NEEDED', 'PENDING'].includes(view.oldAssetCleanup)) throw new TransportError('INVALID_AVATAR_VIEW')
  return view
}

export interface DeactivatedView { status: 'DEACTIVATED'; reactivationEndsAt: string }
export async function deactivateSelf(): Promise<DeactivatedView> {
  const view = await apiFetch<DeactivatedView>('/me/deactivate', { method: 'POST', refresh: 'never', signal: AbortSignal.timeout(10_000) })
  if (view?.status !== 'DEACTIVATED' || !Number.isFinite(Date.parse(view.reactivationEndsAt))) throw new TransportError('INVALID_DEACTIVATION_VIEW')
  return view
}
