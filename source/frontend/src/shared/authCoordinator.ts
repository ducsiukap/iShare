import { ApiError, rawRequest, type RawOptions } from './api'
import type { AccessView, AuthRecord, AuthView, SessionSnapshot, SessionUser } from './authTypes'

export const AUTH_KEY = 'ishare.auth.v1'
export const REFRESH_LOCK = 'ishare-refresh'
export type LogoutResult = { remote: 'revoked' | 'unconfirmed'; local: LocalCleanupState }
export type LocalCleanupState = 'cleared' | 'failed' | 'superseded'
export type SessionState = {
  status: 'loading' | 'guest' | 'ready' | 'unavailable'
  epoch: string | null
  user: SessionUser | null
  access: AccessView | null
  maintenance: boolean
}
export interface AuthEnvironment {
  storage: Pick<Storage, 'getItem' | 'setItem' | 'removeItem'>
  locks?: { request<T>(name: string, run: () => Promise<T>): Promise<T> }
  request: <T>(path: string, options?: RawOptions) => Promise<T>
  uuid: () => string
  publish?: (message: { type: 'changed' | 'cleared' | 'terminating'; epoch: string }) => void
}
const object = (value: unknown): value is Record<string, unknown> => value !== null && typeof value === 'object' && !Array.isArray(value)
const nullableString = (value: unknown) => value === null || typeof value === 'string'
class InvalidAuthRecord extends Error {}
export function isSnapshot(value: unknown): value is SessionSnapshot {
  if (!object(value) || !object(value.user) || !object(value.access)) return false
  const { user, access } = value
  return Number.isSafeInteger(user.id) && Number(user.id) > 0 && ['USER', 'MODERATOR', 'ADMIN'].includes(String(user.role))
    && nullableString(user.username) && nullableString(user.displayName) && nullableString(user.avatarUrl)
    && ['APP', 'VERIFY_EMAIL', 'SETUP', 'BANNED', 'POLICY'].includes(String(access.destination))
    && (access.policyVersionId === null || (Number.isSafeInteger(access.policyVersionId) && Number(access.policyVersionId) > 0))
}
export function isAuthView(value: unknown): value is AuthView {
  return isSnapshot(value) && ['accessToken', 'refreshToken'].every((k) => typeof (value as unknown as Record<string, unknown>)[k] === 'string'
    && ((value as unknown as Record<string, string>)[k]).length > 0)
    && ['accessExpiresAt', 'refreshExpiresAt'].every((k) => typeof (value as unknown as Record<string, unknown>)[k] === 'string'
      && Number.isFinite(Date.parse((value as unknown as Record<string, string>)[k])))
}

/** One owner for tokens, epochs, mutation single-flight and cross-tab coordination. */
export function createAuthCoordinator(env: AuthEnvironment) {
  let record: AuthRecord | null = null
  let generation = 0
  let inflight: Promise<boolean> | null = null
  let booting: Promise<void> | null = null
  let leaving: Promise<{ remote: 'revoked' | 'unconfirmed'; local: LocalCleanupState }> | null = null
  let retryProof: AuthRecord | null = null
  let retryConfirmed = false
  let retryTimer: ReturnType<typeof setTimeout> | null = null
  function discardRetry() { retryProof = null; if (retryTimer !== null) clearTimeout(retryTimer); retryTimer = null }
  function rememberRetry(snapshot: AuthRecord, confirmed = false) {
    discardRetry(); retryProof = snapshot; retryConfirmed = confirmed
    const expire = () => {
      if (!retryProof) return
      const remaining = Math.max(Date.parse(retryProof.auth.accessExpiresAt), Date.parse(retryProof.auth.refreshExpiresAt)) - Date.now()
      if (remaining <= 0) { discardRetry(); notify(); return }
      retryTimer = setTimeout(expire, Math.min(remaining, 2_147_483_647))
    }
    expire()
  }
  const logoutCleaners = new Set<(epoch: string) => void>()
  const blocked = new Set<string>()
  const listeners = new Set<() => void>()
  const cleaners = new Set<(epoch: string) => void>()
  let state: SessionState = { status: 'loading', epoch: null, user: null, access: null, maintenance: false }
  const notify = () => { for (const fn of listeners) fn() }
  const cleanup = (epoch: string) => {
    let ok = true
    for (const fn of cleaners) { try { fn(epoch) } catch { ok = false } }
    return ok
  }
  const publish = (type: 'changed' | 'cleared' | 'terminating', epoch: string) => { try { env.publish?.({ type, epoch }) } catch { /* Storage remains authoritative. */ } }
  function unavailable(error?: unknown) {
    state = { ...state, status: 'unavailable', user: null, access: null,
      maintenance: error instanceof ApiError && object(error.data) && error.data.maintenance === true }
    if (state.epoch) cleanup(state.epoch)
    notify()
  }
  function read(): AuthRecord | null {
    const raw = env.storage.getItem(AUTH_KEY)
    if (raw === null) return null
    let data: unknown
    try { data = JSON.parse(raw) } catch { throw new InvalidAuthRecord('Invalid auth record') }
    if (!object(data) || typeof data.epoch !== 'string' || !data.epoch || !isAuthView(data.auth)
      || (data.pending !== undefined && !['refresh', 'logout'].includes(String(data.pending)))) throw new InvalidAuthRecord('Invalid auth record')
    return data as AuthRecord
  }
  function adopt(next: AuthRecord | null, ready = true) {
    if (next && retryProof && next.epoch !== retryProof.epoch) discardRetry()
    if (next?.pending === 'logout' && record?.pending !== 'logout') { generation++; logoutCleanup(next.epoch) }
    if (record && !next) logoutCleanup(record.epoch)
    if (record?.epoch !== next?.epoch) {
      if (record) cleanup(record.epoch)
      generation++
    }
    record = next
    state = { status: next ? (ready ? 'ready' : 'loading') : 'guest', epoch: next?.epoch ?? null,
      user: ready ? next?.auth.user ?? null : null, access: ready ? next?.auth.access ?? null : null, maintenance: false }
    if (next && (next.pending || blocked.has(next.epoch))) unavailable()
    else notify()
  }
  function sync() {
    const next = read()
    if (JSON.stringify(next) !== JSON.stringify(record)) adopt(next)
    return next
  }
  try { record = read(); state = { ...state, epoch: record?.epoch ?? null } } catch { unavailable() }

  function captureGeneration() { try { sync() } catch { unavailable() }; return generation }
  function invalidateGeneration() { generation++ }
  // Synchronous helpers are private and run only while the shared mutation lock is held.
  function applyUnlocked(auth: AuthView, captured: number): boolean {
    try {
      try { sync() } catch (error) {
        // Explicit successful authentication can replace corrupt content, never denied storage.
        if (!(error instanceof InvalidAuthRecord)) throw error
      }
      if (captured !== generation || !isAuthView(auth)) return false
      const next: AuthRecord = { epoch: env.uuid(), auth }
      env.storage.setItem(AUTH_KEY, JSON.stringify(next))
      discardRetry()
      adopt(next)
      publish('changed', next.epoch)
      return true
    } catch { unavailable(); return false }
  }
  function mergeUnlocked(snapshot: SessionSnapshot, epoch: string): boolean {
    try {
      const current = sync()
      if (!current || current.epoch !== epoch || current.pending || blocked.has(epoch) || !isSnapshot(snapshot)
        || snapshot.user.id !== current.auth.user.id) return false
      const next = { ...current, auth: { ...current.auth, ...snapshot } }
      env.storage.setItem(AUTH_KEY, JSON.stringify(next))
      adopt(next); publish('changed', epoch)
      return true
    } catch { unavailable(); return false }
  }
  function quarantine(epoch: string): LocalCleanupState {
    if (record?.epoch !== epoch && state.epoch !== epoch) return 'superseded'
    blocked.add(epoch); generation++; unavailable(); publish('cleared', epoch)
    return 'failed'
  }
  function clearUnlocked(epoch: string): LocalCleanupState {
    let failed = false
    const observed = record?.epoch
    try {
      const current = sync()
      if (current && current.epoch !== epoch) return 'superseded'
      if (!current) return observed === epoch ? 'cleared' : 'superseded'
    } catch { return quarantine(epoch) }
    blocked.add(epoch)
    generation++
    try { env.storage.removeItem(AUTH_KEY) } catch { failed = true }
    const cleaned = cleanup(epoch)
    record = null
    state = { status: failed || !cleaned ? 'unavailable' : 'guest', epoch: null, user: null, access: null, maintenance: false }
    notify(); publish('cleared', epoch)
    return failed || !cleaned ? 'failed' : 'cleared'
  }
  async function exclusive<T>(run: () => Promise<T>): Promise<T> {
    if (!env.locks) throw new Error('Cross-tab coordination unavailable')
    return env.locks.request(REFRESH_LOCK, run)
  }
  function applyNewAuthIfGeneration(auth: AuthView, captured: number): Promise<boolean> {
    return exclusive(async () => applyUnlocked(auth, captured)).catch(() => { unavailable(); return false })
  }
  function mergeIfEpoch(snapshot: SessionSnapshot, epoch: string): Promise<boolean> {
    return exclusive(async () => mergeUnlocked(snapshot, epoch)).catch(() => {
      if (record?.epoch === epoch) unavailable()
      return false
    })
  }
  function clearIfEpoch(epoch: string): Promise<LocalCleanupState> {
    return exclusive(async () => clearUnlocked(epoch)).catch(() => quarantine(epoch))
  }
  function refreshOnce(): Promise<boolean> {
    if (inflight) return inflight
    const initial = record
    const captured = generation
    inflight = exclusive(async () => {
      const current = sync()
      if (!initial || !current || initial.epoch !== current.epoch || blocked.has(current.epoch)) return false
      // Another tab may have rotated while we waited. Reuse its result, never its old proof.
      if (!current.pending && current.auth.refreshToken !== initial.auth.refreshToken) return true
      if (captured !== generation || current.pending) { unavailable(); return false }
      if (Date.parse(current.auth.refreshExpiresAt) <= Date.now()) { clearUnlocked(current.epoch); return false }
      const pending: AuthRecord = { ...current, pending: 'refresh' }
      env.storage.setItem(AUTH_KEY, JSON.stringify(pending))
      record = pending
      try {
        const auth = await env.request<AuthView>('/auth/refresh', { method: 'POST', expectedStatus: 200, body: { refreshToken: current.auth.refreshToken }, signal: AbortSignal.timeout(10_000) })
        if (!isAuthView(auth) || auth.user.id !== current.auth.user.id) throw new Error('Invalid refresh response')
        const latest = read()
        if (generation !== captured || latest?.epoch !== current.epoch || blocked.has(current.epoch)) return false
        const next: AuthRecord = { epoch: current.epoch, auth }
        env.storage.setItem(AUTH_KEY, JSON.stringify(next))
        adopt(next, !booting); publish('changed', next.epoch)
        return true
      } catch (error) {
        if (read()?.epoch !== current.epoch) { sync(); return false }
        if (error instanceof ApiError && error.status === 401) clearUnlocked(current.epoch)
        else unavailable(error) // Keep pending durably: no retry after an uncertain server outcome.
        return false
      }
    }).catch(() => { unavailable(); return false }).finally(() => { inflight = null })
    return inflight
  }
  function logoutCleanup(epoch: string): boolean {
    let ok = true
    for (const fn of logoutCleaners) { try { fn(epoch) } catch { ok = false } }
    return ok
  }
  function guestMemory(epoch: string) {
    blocked.add(epoch); generation++
    record = null
    state = { status: 'guest', epoch: null, user: null, access: null, maintenance: false }
    notify(); publish('cleared', epoch)
  }
  function finishLogout(epoch: string, priorFailure = false): LocalCleanupState {
    let current: AuthRecord | null
    try { current = read() } catch {
      logoutCleanup(epoch); cleanup(epoch); guestMemory(epoch); return 'failed'
    }
    if (current && current.epoch !== epoch) { adopt(current); return 'superseded' }
    let ok = !priorFailure
    // Separate cleanup owners: token-storage failure must not skip memory/history/cache/stream cleanup.
    try { if (current) env.storage.removeItem(AUTH_KEY) } catch { ok = false }
    if (!logoutCleanup(epoch)) ok = false
    if (!cleanup(epoch)) ok = false
    guestMemory(epoch)
    return ok ? 'cleared' : 'failed'
  }
  async function revokeSnapshot(snapshot: AuthRecord): Promise<'revoked' | 'unconfirmed'> {
    const request = (jwt: boolean) => env.request<unknown>('/auth/logout', {
      method: 'POST', expectedStatus: 200, token: jwt ? snapshot.auth.accessToken : undefined,
      body: jwt ? undefined : { refreshToken: snapshot.auth.refreshToken }, signal: AbortSignal.timeout(10_000),
    })
    const jwt = Date.parse(snapshot.auth.accessExpiresAt) > Date.now()
    if (!jwt && Date.parse(snapshot.auth.refreshExpiresAt) <= Date.now()) return 'unconfirmed'
    try { return await request(jwt) === null ? 'revoked' : 'unconfirmed' }
    catch (failure) {
      if (jwt && failure instanceof ApiError && failure.status === 401 && Date.parse(snapshot.auth.refreshExpiresAt) > Date.now()) {
        try { return await request(false) === null ? 'revoked' : 'unconfirmed' } catch { /* No further automatic attempts. */ }
      }
      return 'unconfirmed'
    }
  }
  function logout() {
    if (leaving) return leaving
    const epoch = record?.epoch ?? state.epoch
    discardRetry(); retryConfirmed = false
    leaving = exclusive(async (): Promise<LogoutResult> => {
      let current: AuthRecord | null
      try { current = sync() } catch {
        if (!epoch) return { remote: 'unconfirmed', local: 'failed' }
        return { remote: 'unconfirmed', local: finishLogout(epoch, true) }
      }
      if (!epoch) return { remote: 'unconfirmed', local: 'superseded' }
      if (!current) return { remote: 'unconfirmed', local: finishLogout(epoch) }
      if (current.epoch !== epoch) return { remote: 'unconfirmed', local: 'superseded' }
      invalidateGeneration()
      const pending: AuthRecord = { ...current, pending: 'logout' }
      let failed = false
      try { env.storage.setItem(AUTH_KEY, JSON.stringify(pending)) } catch { failed = true }
      record = pending; blocked.add(epoch)
      unavailable(); publish('terminating', epoch)
      const remote = await revokeSnapshot(current)
      const local = finishLogout(epoch, failed)
      if ((remote === 'unconfirmed' || local === 'failed') && local !== 'superseded') rememberRetry(current, remote === 'revoked')
      return { remote, local }
    }).catch((): LogoutResult => {
      if (!epoch) return { remote: 'unconfirmed', local: 'failed' }
      // No lock means durable cross-tab mutation is unsafe; stop memory/readers without deleting a newer record.
      if (record?.epoch === epoch) rememberRetry(record)
      logoutCleanup(epoch); cleanup(epoch); guestMemory(epoch)
      return { remote: 'unconfirmed', local: 'failed' }
    }).finally(() => { leaving = null })
    return leaving
  }
  function retryLogout(): Promise<LogoutResult> {
    if (leaving) return leaving
    const captured = retryProof
    if (!captured) return Promise.resolve({ remote: 'unconfirmed', local: 'superseded' })
    leaving = exclusive(async (): Promise<LogoutResult> => {
      const current = read()
      if (current && current.epoch !== captured.epoch) { discardRetry(); adopt(current); return { remote: 'unconfirmed', local: 'superseded' } }
      if (!retryConfirmed && Date.parse(captured.auth.refreshExpiresAt) <= Date.now() && Date.parse(captured.auth.accessExpiresAt) <= Date.now()) {
        discardRetry(); return { remote: 'unconfirmed', local: finishLogout(captured.epoch) }
      }
      const remote = retryConfirmed ? 'revoked' as const : await revokeSnapshot(captured), local = finishLogout(captured.epoch)
      if ((remote === 'revoked' && local === 'cleared') || local === 'superseded') discardRetry()
      retryConfirmed = remote === 'revoked'
      return { remote, local }
    }).catch((): LogoutResult => ({ remote: 'unconfirmed', local: 'failed' })).finally(() => { leaving = null })
    return leaving
  }
  function bootstrapSession(): Promise<void> {
    if (booting) return booting
    booting = (async () => {
      try {
        const current = read()
        adopt(current, false)
        if (!current || current.pending || blocked.has(current.epoch)) return
        const epoch = current.epoch
        let refreshed = false
        if (Date.parse(current.auth.accessExpiresAt) <= Date.now()) {
          if (!(await refreshOnce())) return
          refreshed = true
        }
        const verify = async () => {
          const latest = read()
          if (latest?.epoch !== epoch || latest.pending) return
          const snapshot = await env.request<SessionSnapshot>('/me', { expectedStatus: 200, token: latest.auth.accessToken, signal: AbortSignal.timeout(10_000) })
          if (!(await mergeIfEpoch(snapshot, epoch)) && record?.epoch === epoch) unavailable()
        }
        try {
          await verify()
        } catch (error) {
          if (read()?.epoch !== epoch) { sync(); return }
          if (error instanceof ApiError && error.status === 401 && !refreshed) {
            if (await refreshOnce()) {
              try { await verify() } catch (retryError) {
                if (read()?.epoch !== epoch) { sync(); return }
                if (retryError instanceof ApiError && retryError.status === 401) await clearIfEpoch(epoch)
                else unavailable(retryError)
              }
            }
          }
          else if (error instanceof ApiError && error.status === 401) await clearIfEpoch(epoch)
          else unavailable(error)
        }
      } catch { unavailable() }
    })().finally(() => { booting = null })
    return booting
  }
  function receiveMessage(value: unknown) {
    if (!object(value) || typeof value.epoch !== 'string') return
    try {
      const durable = read()
      if (value.type === 'terminating' && record?.epoch === value.epoch && (!durable || durable.epoch === value.epoch)) { blocked.add(value.epoch); invalidateGeneration(); unavailable() }
      if (value.type === 'changed' && durable?.epoch === value.epoch) adopt(durable)
      if (value.type === 'cleared' && record?.epoch === value.epoch) {
        if (durable && durable.epoch !== value.epoch) adopt(durable)
        else if (!durable) { logoutCleanup(value.epoch); adopt(null) }
        else { blocked.add(value.epoch); invalidateGeneration(); unavailable() }
      }
    } catch { unavailable() }
  }
  return {
    getSession: () => state,
    getToken: () => state.status === 'ready' ? record?.auth.accessToken ?? null : null,
    getRecord: () => record,
    subscribe: (fn: () => void) => { listeners.add(fn); return () => { listeners.delete(fn) } },
    registerCleanup: (fn: (epoch: string) => void) => { cleaners.add(fn); return () => { cleaners.delete(fn) } },
    captureGeneration, invalidateGeneration, applyNewAuthIfGeneration, mergeIfEpoch, clearIfEpoch,
    refreshOnce, bootstrapSession, receiveMessage, logout, retryLogout,
    clearAfterDeactivation: (epoch: string): Promise<LocalCleanupState> => exclusive(async () => finishLogout(epoch)).catch(() => { const result = quarantine(epoch); if (result !== 'superseded') logoutCleanup(epoch); return result }),
    discardLogoutRetry: discardRetry,
    canRetryLogout: () => retryProof !== null,
    registerLogoutCleanup: (fn: (epoch: string) => void) => { logoutCleaners.add(fn); return () => { logoutCleaners.delete(fn) } },
    markUnavailableIfEpoch: (epoch: string | null, error: unknown) => {
      try { sync(); if (state.epoch === epoch) unavailable(error) } catch { if (state.epoch === epoch) unavailable() }
    },
    receiveStorage: () => { try { sync() } catch { unavailable() } },
  }
}

// Access browser capabilities lazily so denial is handled by the same fail-closed paths.
let channel: BroadcastChannel | null = null
try { if (typeof BroadcastChannel !== 'undefined') channel = new BroadcastChannel('ishare-auth') } catch { /* Storage events still synchronize. */ }
export const authCoordinator = createAuthCoordinator({
  storage: {
    getItem: (key) => localStorage.getItem(key), setItem: (key, value) => localStorage.setItem(key, value), removeItem: (key) => localStorage.removeItem(key),
  },
  get locks() { return navigator.locks },
  request: rawRequest,
  uuid: () => crypto.randomUUID(),
  publish: (message) => channel?.postMessage(message),
})
channel?.addEventListener('message', (event) => authCoordinator.receiveMessage(event.data))
window.addEventListener('storage', (event) => {
  if (event.storageArea === localStorage && (event.key === AUTH_KEY || event.key === null)) authCoordinator.receiveStorage()
})
