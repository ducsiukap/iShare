/** ADR-003/User wire contracts and browser-only coordination metadata. */
export type Destination = 'APP' | 'VERIFY_EMAIL' | 'SETUP' | 'BANNED' | 'POLICY'
export type AccessView = { destination: Destination; policyVersionId: number | null }
export type SessionUser = {
  id: number
  username: string | null
  displayName: string | null
  avatarUrl: string | null
  role: 'USER' | 'MODERATOR' | 'ADMIN'
}
export type AuthView = {
  accessToken: string
  accessExpiresAt: string
  refreshToken: string
  refreshExpiresAt: string
  user: SessionUser
  access: AccessView
}
export type SessionSnapshot = { user: SessionUser; access: AccessView }
// Persisted before a mutation: a crashed tab must never replay the old proof.
export type AuthRecord = { epoch: string; auth: AuthView; pending?: 'refresh' | 'logout' }
