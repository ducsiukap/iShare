import { useEffect, useState } from 'react'

/** Giờ hiện tại, cập nhật mỗi giây khi `active`; dùng cho bộ đếm ngược. */
export function useNow(active: boolean): number {
  const [now, setNow] = useState(() => Date.now())
  useEffect(() => {
    if (!active) return
    const id = window.setInterval(() => setNow(Date.now()), 1000)
    return () => window.clearInterval(id)
  }, [active])
  return now
}
