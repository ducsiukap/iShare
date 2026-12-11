/** User wire contracts; shared infrastructure does not import this feature. */
export type { Destination, AccessView, SessionUser, AuthView, SessionSnapshot, AuthRecord } from '@/shared/authTypes'
export type PolicyView = { id: number; version: string; content: string; releasedAt: string }
export type GradeLevel = 'GRADE_10' | 'GRADE_11' | 'GRADE_12'
export type FieldError = { field: string; message: string }
export type VerificationView = { email: string; sentAt: string; nextResendAt: string; delivery: 'SENT' | 'UNCONFIRMED' }
export type RegistrationView = VerificationView & { auth: import('@/shared/authTypes').AuthView }
export type RegisterRequest = { email: string; password: string; repeatPassword: string; policyVersionId: number; policyAccepted: boolean; device: string }
export type SetupRequest = { username: string; displayName: string; bio: string; gradeLevel: GradeLevel | null }

export function isPolicyView(value: unknown): value is PolicyView {
  if (value === null || typeof value !== 'object') return false
  const view = value as Record<string, unknown>
  return Number.isSafeInteger(view.id) && Number(view.id) > 0 && typeof view.version === 'string'
    && typeof view.content === 'string' && typeof view.releasedAt === 'string' && Number.isFinite(Date.parse(view.releasedAt))
}
