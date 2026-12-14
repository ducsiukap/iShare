/** Discovery-owned browser history, never attached to an account or sent to a server. */
export const SEARCH_HISTORY_KEY = 'ishare.search-history.v1'
export function createSearchHistoryStore(storage: Pick<Storage, 'getItem' | 'setItem' | 'removeItem'>) {
 let history: readonly string[] = []
 const listeners = new Set<() => void>()
 const notify = () => { for (const listener of listeners) listener() }
 try { const value: unknown = JSON.parse(storage.getItem(SEARCH_HISTORY_KEY) ?? '[]'); if (Array.isArray(value)) history = value.filter((item): item is string => typeof item === 'string' && !!item.trim()).slice(0, 10) } catch { /* Unavailable history never blocks the private-view cleanup. */ }
 return {
  getSnapshot: () => history,
  subscribe: (listener: () => void) => { listeners.add(listener); return () => { listeners.delete(listener) } },
  remember: (query: string) => {
   const value = query; if (!value.trim()) return
   history = [value, ...history.filter((old) => old !== value)].slice(0, 10); notify()
   try { storage.setItem(SEARCH_HISTORY_KEY, JSON.stringify(history)) } catch { /* Keep the memory fallback. */ }
  },
  clearBrowserHistory: () => {
   history = []; notify()
   // This is the only Discovery history key introduced so far; no theme/locale/token key is touched.
   try { storage.removeItem(SEARCH_HISTORY_KEY) } catch { /* Memory is already cleared. */ }
  },
  sync: (event: Pick<StorageEvent, 'key' | 'newValue'>) => {
   if (event.key !== SEARCH_HISTORY_KEY && event.key !== null) return
   try { const value: unknown = JSON.parse(event.newValue ?? '[]'); history = Array.isArray(value) ? [...new Set(value.filter((item): item is string => typeof item === 'string' && !!item.trim()))].slice(0, 10) : []; notify() } catch { /* Ignore malformed external data. */ }
  },
 }
}
export const searchHistory = createSearchHistoryStore({ getItem: (key) => localStorage.getItem(key), setItem: (key, value) => localStorage.setItem(key, value), removeItem: (key) => localStorage.removeItem(key) })

export function connectSearchHistory() {
 const receiveStorage = (event: StorageEvent) => searchHistory.sync(event)
 window.addEventListener('storage', receiveStorage)
 const channel = typeof BroadcastChannel === 'undefined' ? null : new BroadcastChannel('ishare-auth')
 const receiveLogout = (event: MessageEvent) => { if (['logout', 'cleared', 'terminating'].includes(event.data?.type) || event.data?.kind === 'logout') searchHistory.clearBrowserHistory() }
 channel?.addEventListener('message', receiveLogout)
 return () => { window.removeEventListener('storage', receiveStorage); channel?.close() }
}
