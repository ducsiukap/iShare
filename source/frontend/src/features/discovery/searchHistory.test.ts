import { expect,it,vi } from 'vitest'
import { connectSearchHistory, createSearchHistoryStore, searchHistory, SEARCH_HISTORY_KEY } from './searchHistory'
it('keeps ten local queries and clears memory and its durable key independently',()=>{
 const values=new Map<string,string>([['theme','dark'],['locale','vi']]);const storage={getItem:(k:string)=>values.get(k)??null,setItem:(k:string,v:string)=>{values.set(k,v)},removeItem:vi.fn((k:string)=>{values.delete(k)})}
 const history=createSearchHistoryStore(storage)
 for(let i=0;i<11;i++)history.remember('query '+i)
 expect(history.getSnapshot()).toHaveLength(10);expect(history.getSnapshot()[0]).toBe('query 10')
 history.clearBrowserHistory();expect(history.getSnapshot()).toEqual([]);expect(values.has(SEARCH_HISTORY_KEY)).toBe(false);expect(values.get('theme')).toBe('dark');expect(values.get('locale')).toBe('vi')
 history.remember('private');storage.removeItem.mockImplementation(()=>{throw new Error('denied')})
 expect(()=>history.clearBrowserHistory()).not.toThrow();expect(history.getSnapshot()).toEqual([])
})
it('clears through real storage events and common auth logout broadcasts', () => {
 let receive: ((event: MessageEvent) => void) | undefined
 const close = vi.fn()
 vi.stubGlobal('BroadcastChannel', class { addEventListener(_type: string, listener: (event: MessageEvent) => void) { receive = listener }; close = close })
 const disconnect = connectSearchHistory()
 try {
  searchHistory.remember('riêng tư')
  window.dispatchEvent(new StorageEvent('storage', { key: SEARCH_HISTORY_KEY, newValue: '["tab khác"]' }))
  expect(searchHistory.getSnapshot()).toEqual(['tab khác'])
  receive?.({ data: { type: 'cleared', epoch: 'test' } } as MessageEvent)
  expect(searchHistory.getSnapshot()).toEqual([])
 } finally { disconnect(); vi.unstubAllGlobals() }
 expect(close).toHaveBeenCalledOnce()
})
it('preserves exact original text and accepts external updates',()=>{
 const store=createSearchHistoryStore({getItem:()=>null,setItem:()=>{throw Error('denied')},removeItem:()=>{throw Error('denied')}})
 store.remember(' Toán ');store.remember('toán');store.remember(' Toán ');store.remember('   ')
 expect(store.getSnapshot()).toEqual([' Toán ','toán'])
 store.sync({key:SEARCH_HISTORY_KEY,newValue:JSON.stringify(['Khác'])});expect(store.getSnapshot()).toEqual(['Khác'])
 store.sync({key:SEARCH_HISTORY_KEY,newValue:null});expect(store.getSnapshot()).toEqual([])
})
