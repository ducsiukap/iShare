import { expect,it,vi } from 'vitest'
import { createSearchHistoryStore,SEARCH_HISTORY_KEY } from './searchHistory'
it('keeps ten local queries and clears memory and its durable key independently',()=>{
 const values=new Map<string,string>([['theme','dark'],['locale','vi']]);const storage={getItem:(k:string)=>values.get(k)??null,setItem:(k:string,v:string)=>{values.set(k,v)},removeItem:vi.fn((k:string)=>{values.delete(k)})}
 const history=createSearchHistoryStore(storage)
 for(let i=0;i<11;i++)history.remember('query '+i)
 expect(history.getSnapshot()).toHaveLength(10);expect(history.getSnapshot()[0]).toBe('query 10')
 history.clearBrowserHistory();expect(history.getSnapshot()).toEqual([]);expect(values.has(SEARCH_HISTORY_KEY)).toBe(false);expect(values.get('theme')).toBe('dark');expect(values.get('locale')).toBe('vi')
 history.remember('private');storage.removeItem.mockImplementation(()=>{throw new Error('denied')})
 expect(()=>history.clearBrowserHistory()).toThrow();expect(history.getSnapshot()).toEqual([])
})
