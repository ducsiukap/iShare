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
   const value = query.trim(); if (!value) return
   history = [value, ...history.filter((old) => old !== value)].slice(0, 10); notify()
   storage.setItem(SEARCH_HISTORY_KEY, JSON.stringify(history))
  },
  clearBrowserHistory: () => {
   history = []; notify()
   // This is the only Discovery history key introduced so far; no theme/locale/token key is touched.
   storage.removeItem(SEARCH_HISTORY_KEY)
  },
 }
}
export const searchHistory = createSearchHistoryStore({ getItem: (key) => localStorage.getItem(key), setItem: (key, value) => localStorage.setItem(key, value), removeItem: (key) => localStorage.removeItem(key) })
