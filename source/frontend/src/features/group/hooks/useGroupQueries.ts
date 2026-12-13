import { useCallback, useEffect, useRef, useState } from 'react'
import { useSession } from '@/shared/auth'
import { listGroups } from '../api'
import type { GroupCardView } from '../types'

export function useGroupDirectoryQuery() {
  const session = useSession()
  const [items, setItems] = useState<GroupCardView[]>([])
  const [nextCursor, setNextCursor] = useState<string | null>(null)
  const [loading, setLoading] = useState(true)
  const [loadingMore, setLoadingMore] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const reqSeq = useRef(0)

  const load = useCallback(async () => {
    const seq = ++reqSeq.current
    setLoading(true)
    setError(null)
    try {
      const page = await listGroups(null)
      if (seq !== reqSeq.current) return
      setItems(page.items)
      setNextCursor(page.nextCursor)
    } catch (err) {
      if (seq !== reqSeq.current) return
      setError(err)
      setItems([])
      setNextCursor(null)
    } finally {
      if (seq === reqSeq.current) setLoading(false)
    }
  }, [])

  const loadMore = useCallback(async () => {
    if (!nextCursor || loadingMore) return
    const seq = reqSeq.current
    setLoadingMore(true)
    try {
      const page = await listGroups(nextCursor)
      if (seq !== reqSeq.current) return
      setItems((prev) => [...prev, ...page.items])
      setNextCursor(page.nextCursor)
    } catch (err) {
      if (seq === reqSeq.current) setError(err)
    } finally {
      if (seq === reqSeq.current) setLoadingMore(false)
    }
  }, [loadingMore, nextCursor])

  useEffect(() => {
    void load()
  }, [load, session.epoch])

  return { items, setItems, nextCursor, loading, loadingMore, error, reload: load, loadMore }
}
