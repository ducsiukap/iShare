import { useCallback, useRef, useState } from 'react'

export function useAsyncAction<TArgs extends unknown[], TResult>(
  fn: (...args: TArgs) => Promise<TResult>,
) {
  const [pending, setPending] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const lockRef = useRef(false)

  const run = useCallback(
    async (...args: TArgs): Promise<TResult | null> => {
      if (lockRef.current) return null
      lockRef.current = true
      setPending(true)
      setError(null)
      try {
        return await fn(...args)
      } catch (err) {
        setError(err)
        return null
      } finally {
        lockRef.current = false
        setPending(false)
      }
    },
    [fn],
  )

  return { run, pending, error, setError }
}
