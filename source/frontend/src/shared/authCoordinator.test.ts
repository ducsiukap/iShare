import { describe, expect, it, vi } from 'vitest'
import { AUTH_KEY, createAuthCoordinator, type AuthEnvironment } from './authCoordinator'
import { ApiError } from './api'
import type { AuthView } from './authTypes'

const auth = (token = 'one', id = 1): AuthView => ({
  accessToken: `access-${token}`, accessExpiresAt: '2099-01-01T00:00:00Z',
  refreshToken: `refresh-${token}`, refreshExpiresAt: '2099-02-01T00:00:00Z',
  user: { id, username: 'member', displayName: null, avatarUrl: null, role: 'USER' },
  access: { destination: 'APP', policyVersionId: null },
})
function harness() {
  const values = new Map<string, string>()
  const storage = {
    getItem: vi.fn((key: string) => values.get(key) ?? null),
    setItem: vi.fn((key: string, value: string) => { values.set(key, value) }),
    removeItem: vi.fn((key: string) => { values.delete(key) }),
  }
  let queue: Promise<unknown> = Promise.resolve()
  const locks = { request: <T,>(_name: string, run: () => Promise<T>): Promise<T> => {
    const next = queue.then(run)
    queue = next.catch(() => undefined)
    return next
  } }
  const request = vi.fn().mockResolvedValue(auth('two'))
  let serial = 0
  const environment: AuthEnvironment = { storage, locks, request, uuid: () => `epoch-${++serial}` }
  return { storage, request, environment, tab: () => createAuthCoordinator(environment) }
}
describe('auth coordinator', () => {
  it('writes one token record and rejects a response captured before logout', async () => {
    const h = harness(), a = h.tab()
    expect(await a.applyNewAuthIfGeneration(auth(), a.captureGeneration())).toBe(true)
    const epoch = a.getSession().epoch!
    expect(JSON.parse(h.storage.getItem(AUTH_KEY)!).epoch).toBe(epoch)
    expect(h.storage.setItem).toHaveBeenCalledTimes(1)
    const generation = a.captureGeneration()
    a.invalidateGeneration()
    expect(await a.clearIfEpoch(epoch)).toBe('cleared')
    expect(await a.applyNewAuthIfGeneration(auth('late'), generation)).toBe(false)
    expect(a.getSession().status).toBe('guest')
  })
  it('serializes two tabs and re-reads rotated proof after lock acquisition', async () => {
    const h = harness(), a = h.tab()
    await a.applyNewAuthIfGeneration(auth(), a.captureGeneration())
    const b = h.tab()
    await Promise.all([a.refreshOnce(), b.refreshOnce(), a.refreshOnce()])
    expect(h.request).toHaveBeenCalledTimes(1)
    expect(h.request.mock.calls[0][1].body).toEqual({ refreshToken: 'refresh-one' })
    expect(a.getSession().epoch).toBe(b.getSession().epoch)
    expect(b.getToken()).toBe('access-two')
  })
  it('persists pending before sending; never replays an unknown outcome, even after reload', async () => {
    const h = harness(), a = h.tab()
    await a.applyNewAuthIfGeneration(auth(), a.captureGeneration())
    h.request.mockImplementation(async () => {
      expect(JSON.parse(h.storage.getItem(AUTH_KEY)!).pending).toBe('refresh')
      throw new TypeError('connection lost after server commit')
    })
    expect(await a.refreshOnce()).toBe(false)
    expect(a.getSession().status).toBe('unavailable')
    expect(a.getToken()).toBeNull()
    expect(await h.tab().refreshOnce()).toBe(false)
    expect(h.request).toHaveBeenCalledTimes(1)
  })
  it('does not send proof when storage or cross-tab locks are unavailable', async () => {
    const h = harness(), a = h.tab()
    await a.applyNewAuthIfGeneration(auth(), a.captureGeneration())
    h.storage.setItem.mockImplementation(() => { throw new Error('quota') })
    expect(await a.refreshOnce()).toBe(false)
    expect(h.request).not.toHaveBeenCalled()
    expect(a.getSession().status).toBe('unavailable')
    h.environment.locks = undefined
    expect(await h.tab().refreshOnce()).toBe(false)
    expect(h.request).not.toHaveBeenCalled()
  })
  it('ignores stale merges and clear messages after another tab switches accounts', async () => {
    const h = harness(), a = h.tab()
    await a.applyNewAuthIfGeneration(auth(), a.captureGeneration())
    const old = a.getSession().epoch!, generation = a.captureGeneration()
    const b = h.tab()
    await b.applyNewAuthIfGeneration(auth('other', 2), b.captureGeneration())
    expect(await a.clearIfEpoch(old)).toBe('superseded')
    expect(await a.mergeIfEpoch({ user: auth().user, access: auth().access }, old)).toBe(false)
    expect(await a.applyNewAuthIfGeneration(auth('late'), generation)).toBe(false)
    a.receiveMessage({ type: 'cleared', epoch: old })
    expect(a.getSession().user?.id).toBe(2)
  })
  it('cleans resources independently when durable removal fails', async () => {
    const h = harness(), a = h.tab()
    await a.applyNewAuthIfGeneration(auth(), a.captureGeneration())
    const later = vi.fn()
    a.registerCleanup(() => { throw new Error('history denied') })
    a.registerCleanup(later)
    h.storage.removeItem.mockImplementation(() => { throw new Error('storage denied') })
    expect(await a.clearIfEpoch(a.getSession().epoch!)).toBe('failed')
    expect(later).toHaveBeenCalledTimes(1)
    expect(a.getToken()).toBeNull()
    expect(a.getSession().status).toBe('unavailable')
  })
  it('bootstraps through /me and keeps network failure distinct from a guest', async () => {
    const h = harness(), a = h.tab()
    await a.applyNewAuthIfGeneration(auth(), a.captureGeneration())
    const b = h.tab()
    expect(b.getSession().status).toBe('loading')
    h.request.mockRejectedValue(new TypeError('offline'))
    await b.bootstrapSession()
    expect(b.getSession().status).toBe('unavailable')
    expect(h.request.mock.calls[0][0]).toBe('/me')
    expect(h.storage.getItem(AUTH_KEY)).not.toBeNull()
    h.request.mockResolvedValue({ user: auth().user, access: { destination: 'POLICY', policyVersionId: 7 } })
    await b.bootstrapSession()
    expect(b.getSession().status).toBe('ready')
    expect(b.getSession().access?.destination).toBe('POLICY')
  })
  it('clears a rejected refresh and preserves maintenance as unavailable', async () => {
    const h = harness(), a = h.tab()
    await a.applyNewAuthIfGeneration(auth(), a.captureGeneration())
    h.request.mockRejectedValue(new ApiError(503, 'busy', { maintenance: true }))
    expect(await a.refreshOnce()).toBe(false)
    expect(a.getSession()).toMatchObject({ status: 'unavailable', maintenance: true })
    await a.applyNewAuthIfGeneration(auth('new'), a.captureGeneration())
    h.request.mockRejectedValue(new ApiError(401, 'rejected', null))
    expect(await a.refreshOnce()).toBe(false)
    expect(a.getSession().status).toBe('guest')
  })
  it('serializes logout with refresh; never refreshes while logging out', async () => {
    const h = harness(), a = h.tab()
    await a.applyNewAuthIfGeneration(auth(), a.captureGeneration())
    h.request.mockImplementation(async (path: string) => path === '/auth/refresh' ? auth('two') : null)
    const refreshing = a.refreshOnce()
    const leaving = a.logout()
    await refreshing
    expect(await leaving).toEqual({ remote: 'revoked', local: 'cleared' })
    expect(h.request.mock.calls.map((call) => call[0])).toEqual(['/auth/refresh', '/auth/logout'])
    expect(h.request.mock.calls[1][1].token).toBe('access-two')
    expect(await a.refreshOnce()).toBe(false)
    expect(a.getSession().status).toBe('guest')
  })
  it('does not restore auth captured before a delayed logout finishes', async () => {
    const h = harness(), a = h.tab()
    await a.applyNewAuthIfGeneration(auth(), a.captureGeneration())
    let finish!: (value: unknown) => void
    h.request.mockImplementation(() => new Promise((resolve) => { finish = resolve }))
    const b = h.tab(), generation = b.captureGeneration()
    const leaving = a.logout()
    await vi.waitFor(() => expect(finish).toBeTypeOf('function'))
    const installing = b.applyNewAuthIfGeneration(auth('other', 2), generation)
    finish(null)
    expect((await leaving).local).toBe('cleared')
    expect(await installing).toBe(false)
    expect(a.getSession().status).toBe('guest')
  })
  it('verifies /me after an expired-access bootstrap refresh', async () => {
    const h = harness(), a = h.tab()
    await a.applyNewAuthIfGeneration({ ...auth(), accessExpiresAt: '2000-01-01T00:00:00Z' }, a.captureGeneration())
    h.request.mockImplementation(async (path: string) => path === '/auth/refresh' ? auth('two') : { user: auth().user, access: auth().access })
    await h.tab().bootstrapSession()
    expect(h.request.mock.calls.map((call) => call[0])).toEqual(['/auth/refresh', '/me'])
  })
  it('queues snapshot merges behind the rotation lock and preserves the latest token pair', async () => {
    const h = harness(), a = h.tab()
    await a.applyNewAuthIfGeneration(auth(), a.captureGeneration())
    const epoch = a.getSession().epoch!
    let release!: () => void
    const held = h.environment.locks!.request('ishare-refresh', async () => {
      await new Promise<void>((resolve) => { release = resolve })
      h.storage.setItem(AUTH_KEY, JSON.stringify({ epoch, auth: auth('rotated') }))
    })
    await vi.waitFor(() => expect(release).toBeTypeOf('function'))
    const merging = a.mergeIfEpoch({ user: auth().user, access: auth().access }, epoch)
    try { expect(h.storage.setItem).toHaveBeenCalledTimes(1) } finally { release() }
    await held
    expect(await merging).toBe(true)
    expect(JSON.parse(h.storage.getItem(AUTH_KEY)!).auth.refreshToken).toBe('refresh-rotated')
  })
  it('queues clear behind a new login installation and preserves the new epoch', async () => {
    const h = harness(), a = h.tab()
    await a.applyNewAuthIfGeneration(auth(), a.captureGeneration())
    const epoch = a.getSession().epoch!
    let release!: () => void
    const held = h.environment.locks!.request('ishare-refresh', async () => {
      await new Promise<void>((resolve) => { release = resolve })
      h.storage.setItem(AUTH_KEY, JSON.stringify({ epoch: 'new-epoch', auth: auth('other', 2) }))
    })
    await vi.waitFor(() => expect(release).toBeTypeOf('function'))
    const clearing = a.clearIfEpoch(epoch)
    try { expect(h.storage.removeItem).not.toHaveBeenCalled() } finally { release() }
    await held
    expect(await clearing).toBe('superseded')
    expect(JSON.parse(h.storage.getItem(AUTH_KEY)!).epoch).toBe('new-epoch')
  })
  it('ignores a stale /me retry error after another login is adopted', async () => {
    const h = harness(), a = h.tab()
    await a.applyNewAuthIfGeneration(auth(), a.captureGeneration())
    let reject!: (reason: unknown) => void
    h.request.mockRejectedValueOnce(new ApiError(401, 'expired', null))
      .mockResolvedValueOnce(auth('two'))
      .mockImplementationOnce(() => new Promise((_resolve, failure) => { reject = failure }))
    const bootstrap = a.bootstrapSession()
    await vi.waitFor(() => expect(reject).toBeTypeOf('function'))
    const b = h.tab()
    await b.applyNewAuthIfGeneration(auth('other', 2), b.captureGeneration())
    a.receiveStorage()
    reject(new ApiError(503, 'busy', null))
    await bootstrap
    expect(a.getSession()).toMatchObject({ status: 'ready', user: { id: 2 } })
  })
  it('permits explicit new auth to replace malformed content but fails closed on inaccessible storage', async () => {
    const h = harness()
    h.storage.setItem(AUTH_KEY, '{broken')
    const a = h.tab()
    expect(a.getSession().status).toBe('unavailable')
    expect(await a.applyNewAuthIfGeneration(auth(), a.captureGeneration())).toBe(true)
    expect(a.getSession().status).toBe('ready')
    h.storage.getItem.mockImplementation(() => { throw new Error('denied') })
    expect(await a.applyNewAuthIfGeneration(auth('new'), a.captureGeneration())).toBe(false)
    expect(a.getToken()).toBeNull()
  })
})

describe('T08 logout proof and cleanup', () => {
 it('falls back from JWT401 once using the captured refresh, never refresh endpoint', async()=>{
  const h=harness(),a=h.tab();await a.applyNewAuthIfGeneration(auth(),a.captureGeneration())
  h.request.mockRejectedValueOnce(new ApiError(401,'expired',null)).mockResolvedValueOnce(null)
  expect(await a.logout()).toEqual({remote:'revoked',local:'cleared'})
  expect(h.request.mock.calls.map(c=>c[0])).toEqual(['/auth/logout','/auth/logout'])
  expect(h.request.mock.calls[1][1]).toMatchObject({body:{refreshToken:'refresh-one'}})
  expect(h.request.mock.calls[1][1].token).toBeUndefined()
 })
 it('does not accept a non-null logout acknowledgement',async()=>{
  const h=harness(),a=h.tab();await a.applyNewAuthIfGeneration(auth(),a.captureGeneration())
  expect(await a.logout()).toEqual({remote:'unconfirmed',local:'cleared'})
 })
 it('cleans independently when writing the logout marker fails',async()=>{
  const h=harness(),a=h.tab();await a.applyNewAuthIfGeneration(auth(),a.captureGeneration());const cleanup=vi.fn();a.registerCleanup(cleanup)
  h.storage.setItem.mockImplementation(()=>{throw new Error('denied')})
  const result=await a.logout();expect(result.local).toBe('failed');expect(a.getSession().status).toBe('guest');expect(a.getToken()).toBeNull();expect(cleanup).toHaveBeenCalled()
 })
 it('keeps memory guest when deletion fails and does not auto refresh',async()=>{
  const h=harness(),a=h.tab();await a.applyNewAuthIfGeneration(auth(),a.captureGeneration());h.request.mockResolvedValue(null)
  h.storage.removeItem.mockImplementation(()=>{throw new Error('denied')})
  expect((await a.logout()).local).toBe('failed');expect(a.getSession().status).toBe('guest');expect(await a.refreshOnce()).toBe(false)
 })
 it('permits manual memory-only retry after an unknown result and drops it on a new login',async()=>{
  const h=harness(),a=h.tab();await a.applyNewAuthIfGeneration(auth(),a.captureGeneration());h.request.mockRejectedValueOnce(new Error('offline')).mockResolvedValue(null)
  expect((await a.logout()).remote).toBe('unconfirmed');expect((await a.retryLogout()).remote).toBe('revoked')
  await a.applyNewAuthIfGeneration(auth('new'),a.captureGeneration());await a.retryLogout();expect(h.request).toHaveBeenCalledTimes(2)
 })
 it('cleans locally with a failed result when cross-tab locking is unavailable',async()=>{
  const h=harness(),a=h.tab();await a.applyNewAuthIfGeneration(auth(),a.captureGeneration());h.environment.locks=undefined
  const cleanup=vi.fn();a.registerCleanup(cleanup);expect((await a.logout()).local).toBe('failed');expect(a.getSession().status).toBe('guest');expect(cleanup).toHaveBeenCalled()
 })
})

it('stops a matching tab on a scoped terminating signal even if the durable marker could not be written', async()=>{
 const h=harness(),a=h.tab();await a.applyNewAuthIfGeneration(auth(),a.captureGeneration());const b=h.tab();await b.bootstrapSession();const epoch=a.getSession().epoch!
 b.receiveMessage({type:'terminating',epoch});expect(b.getToken()).toBeNull();expect(await b.refreshOnce()).toBe(false)
})
it('can retry failed local cleanup after remote ack without another remote request', async()=>{
 const h=harness(),a=h.tab();await a.applyNewAuthIfGeneration(auth(),a.captureGeneration());h.request.mockResolvedValue(null)
 h.storage.removeItem.mockImplementationOnce(()=>{throw new Error('denied')})
 expect(await a.logout()).toEqual({remote:'revoked',local:'failed'})
 expect(await a.retryLogout()).toEqual({remote:'revoked',local:'cleared'});expect(h.request).toHaveBeenCalledTimes(1)
})
it('does not use another account proof when an old retry returns late',async()=>{
 const h=harness(),a=h.tab();await a.applyNewAuthIfGeneration(auth(),a.captureGeneration());h.request.mockRejectedValue(new Error('offline'));await a.logout()
 const b=h.tab();await b.applyNewAuthIfGeneration(auth('new',2),b.captureGeneration());const calls=h.request.mock.calls.length
 expect((await a.retryLogout()).local).toBe('superseded');expect(h.request).toHaveBeenCalledTimes(calls);expect(a.getSession().user?.id).toBe(2)
})

it('expires memory retry proof without persisting a retry queue',async()=>{
 vi.useFakeTimers();try{
  const h=harness(),a=h.tab();const expires=new Date(Date.now()+1000).toISOString();await a.applyNewAuthIfGeneration({...auth(),accessExpiresAt:expires,refreshExpiresAt:expires},a.captureGeneration());h.request.mockRejectedValue(new Error('offline'))
  await a.logout();expect(a.canRetryLogout()).toBe(true);vi.advanceTimersByTime(1001);expect(a.canRetryLogout()).toBe(false);expect(h.storage.getItem(AUTH_KEY)).toBeNull()
 }finally{vi.useRealTimers()}
})

it('still reports old-epoch cleanup failure when another tab already removed the durable record',async()=>{
 const h=harness(),a=h.tab();await a.applyNewAuthIfGeneration(auth(),a.captureGeneration());a.registerLogoutCleanup(()=>{throw new Error('history denied')})
 h.storage.removeItem(AUTH_KEY)
 expect(await a.logout()).toEqual({remote:'unconfirmed',local:'failed'});expect(h.request).not.toHaveBeenCalled();expect(a.getSession().status).toBe('guest')
})

it('cleans confirmed deactivation without another server command and protects a new login', async () => {
  const h = harness(), a = h.tab(), clean = vi.fn()
  a.registerLogoutCleanup(clean)
  await a.applyNewAuthIfGeneration(auth(), a.captureGeneration())
  const old = a.getSession().epoch!
  expect(await a.clearAfterDeactivation(old)).toBe('cleared'); expect(clean).toHaveBeenCalledWith(old); expect(h.request).not.toHaveBeenCalled()
  await a.applyNewAuthIfGeneration(auth('new', 2), a.captureGeneration())
  expect(await a.clearAfterDeactivation(old)).toBe('superseded'); expect(a.getSession().user?.id).toBe(2)
})
