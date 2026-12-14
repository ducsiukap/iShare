import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react'
import { apiFetch } from '@/shared/api'
import type { FeedPage, FeedTab } from '../types'
import type { TrendingPost } from '../api'
export function useTemporalFeed(tab: FeedTab, epoch: unknown, enabled: boolean) {
 const [items, setItems] = useState<TrendingPost[]>([]), [page, setPage] = useState<FeedPage | null>(null)
 const [pending, setPending] = useState(true), [busy, setBusy] = useState(false), [error, setError] = useState(false), [hasNew, setHasNew] = useState(false)
 const generation = useRef(0), inFlight = useRef(false), hintFlight = useRef(false), head = useRef<string | null>(null)
 const anchorToRestore=useRef<{id:string;top:number;generation:number}|null>(null)
 useLayoutEffect(()=>{
  const anchor=anchorToRestore.current
  if(!anchor)return
  anchorToRestore.current=null
  const previous=document.documentElement.style.overflowAnchor
  document.documentElement.style.overflowAnchor='none'
  const restore=()=>{
   if(anchor.generation!==generation.current)return
   const element=document.querySelector<HTMLElement>('[data-feed-post="'+anchor.id+'"]')
   if(element){const delta=element.getBoundingClientRect().top-anchor.top;if(Math.abs(delta)>0.5)window.scrollBy(0,delta)}
  }
  restore()
  const observer=typeof ResizeObserver!=='undefined'?new ResizeObserver(restore):null
  const container=document.querySelector('.is-feed');if(container)observer?.observe(container)
  const timer=setTimeout(()=>{observer?.disconnect();document.documentElement.style.overflowAnchor=previous},2000)
  return ()=>{clearTimeout(timer);observer?.disconnect();document.documentElement.style.overflowAnchor=previous}
 },[items])
 const request = useCallback((query: Record<string,string | undefined>, signal?: AbortSignal) => apiFetch<FeedPage>('/feed', { query: { tab, ...query }, signal, handles: e => [400,401,409,503].includes(e.status) }), [tab])
 const load = useCallback(async (reset = false) => {
  if (!enabled || inFlight.current) return
  inFlight.current = true; const current = generation.current; setBusy(true); setError(false)
  try {
   const result = await request(reset ? {} : { cursor: page?.nextCursor ?? undefined })
   if (current !== generation.current) return
   setPage(result); head.current = result.head
   setItems(old => reset ? result.items : [...new Map([...old,...result.items].map(p => [p.id,p])).values()])
  } catch { if (current === generation.current) setError(true) }
  finally { if (current === generation.current) { setPending(false); setBusy(false); inFlight.current = false } }
 }, [enabled, request, page?.nextCursor])
 useEffect(() => {
  generation.current++; inFlight.current = false; hintFlight.current = false; head.current = null
  setItems([]); setPage(null); setHasNew(false); setError(false); setPending(enabled)
  if (!enabled) return
  const controller = new AbortController(), current = generation.current
  void request({}, controller.signal).then(result => {
   if (current !== generation.current) return
   setItems(result.items); setPage(result); head.current = result.head; setPending(false)
  }).catch(() => { if (current === generation.current && !controller.signal.aborted) { setError(true); setPending(false) } })
  return () => { generation.current++; controller.abort() }
 }, [tab, epoch, enabled, request])
 useEffect(() => {
  if (!enabled) return
  const timer = setInterval(() => {
   if (!head.current || hintFlight.current || inFlight.current) return
   const current = generation.current; hintFlight.current = true
   void apiFetch<{ hasNew: boolean }>('/feed/new-count', { query: { tab, after: head.current }, handles: e => [400,401,409,503].includes(e.status) })
    .then(result => { if (current === generation.current) setHasNew(result.hasNew) })
    .catch(() => {}).finally(() => { if (current === generation.current) hintFlight.current = false })
  }, 30_000)
  return () => clearInterval(timer)
 }, [tab, epoch, enabled])
 const prepend = useCallback(async () => {
  if (!enabled || !head.current || inFlight.current) return
  inFlight.current = true; const current = generation.current; setBusy(true); setError(false)
  const anchor = [...document.querySelectorAll<HTMLElement>('[data-feed-post]')].find(e => e.getBoundingClientRect().bottom > 0)
  const anchorId = anchor?.dataset.feedPost, top = anchor?.getBoundingClientRect().top ?? 0
  try {
   const buffer: TrendingPost[] = []; let next: string | null = null, newHead: string | null = null
   do {
    const result = await request(next ? { prependCursor: next } : { after: head.current })
    if (current !== generation.current) return
    buffer.push(...result.items); newHead = result.head; next = result.prependCursor
   } while (next)
   if (current !== generation.current) return
   head.current = newHead; setHasNew(false)
   if(anchorId)anchorToRestore.current={id:anchorId,top,generation:current}
   setItems(old => [...new Map([...buffer,...old].map(p => [p.id,p])).values()])
  } catch { if (current === generation.current) setError(true) }
  finally { if (current === generation.current) { inFlight.current = false; setBusy(false) } }
 }, [enabled,request])
 return { items, page, pending, busy, error, hasNew, load, prepend }
}
