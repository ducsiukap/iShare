import { act, cleanup, renderHook } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { useTemporalFeed } from './useTemporalFeed'
const f=vi.hoisted(()=>({fetch:vi.fn()}))
vi.mock('@/shared/api',()=>({apiFetch:f.fetch}))
const post=(id:number)=>({id,title:'Post '+id,topics:[],tags:[]})
const page=(ids:number[],prependCursor:string|null=null)=>({items:ids.map(post),head:'new-head',nextCursor:'old-tail',prependCursor,hasMore:Boolean(prependCursor),scopeFingerprint:'scope',emptyReason:null})
beforeEach(()=>{vi.useFakeTimers();f.fetch.mockReset()})
afterEach(()=>{cleanup();vi.useRealTimers()})
it('polls once per30s and drains every prepend page atomically',async()=>{
 f.fetch.mockResolvedValueOnce(page([1])).mockResolvedValueOnce({hasNew:true})
 const {result}=renderHook(()=>useTemporalFeed('newest','guest',true))
 await act(async()=>{})
 expect(result.current.items.map(p=>p.id)).toEqual([1])
 await act(async()=>{vi.advanceTimersByTime(30000)})
 expect(result.current.hasNew).toBe(true)
 let finish:((value:unknown)=>void)|undefined
 f.fetch.mockResolvedValueOnce(page([4,3],'next')).mockImplementationOnce(()=>new Promise(resolve=>{finish=resolve}))
 let operation:Promise<void>
 await act(async()=>{operation=result.current.prepend();await Promise.resolve()})
 expect(result.current.items.map(p=>p.id)).toEqual([1])
 await act(async()=>{finish!(page([2]));await operation})
 expect(result.current.items.map(p=>p.id)).toEqual([4,3,2,1])
 expect(f.fetch.mock.calls[3][1].query.prependCursor).toBe('next')
 expect(result.current.page?.nextCursor).toBe('old-tail')
})
it('discards partial prepend buffer on409/503 and retains old cards',async()=>{
 for(const status of [409,503]){
  f.fetch.mockReset().mockResolvedValueOnce(page([1]))
  const {result,unmount}=renderHook(()=>useTemporalFeed('newest','guest',true))
  await act(async()=>{})
  f.fetch.mockResolvedValueOnce(page([3],'next')).mockRejectedValueOnce({status})
  await act(async()=>{await result.current.prepend()})
  expect(result.current.items.map(p=>p.id)).toEqual([1])
  expect(result.current.error).toBe(true)
  unmount()
 }
})
it('ignores response from old tab or viewer generation',async()=>{
 let finish:((value:unknown)=>void)|undefined
 f.fetch.mockImplementationOnce(()=>new Promise(resolve=>{finish=resolve})).mockResolvedValueOnce(page([9]))
 const {result,rerender}=renderHook(({epoch})=>useTemporalFeed('newest',epoch,true),{initialProps:{epoch:'old'}})
 rerender({epoch:'new'})
 await act(async()=>{})
 await act(async()=>{finish!(page([1]))})
 expect(result.current.items.map(p=>p.id)).toEqual([9])
})
