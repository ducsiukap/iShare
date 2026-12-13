import { useContext, useEffect, type ReactNode } from 'react'
import { UNSAFE_DataRouterContext, useBlocker } from 'react-router'

export interface LeaveGuardProps {
  /** Còn nội dung chưa gửi: rời trang hoặc đóng tab thì phải hỏi. */
  active: boolean
  /** Hộp xác nhận của màn hình; chỉ dựng khi việc rời trang bị chặn. `proceed` bỏ nội dung và đi tiếp, `stay` ở lại. */
  confirm: (choice: { proceed: () => void; stay: () => void }) => ReactNode
}

function RouteBlock({ active, confirm }: LeaveGuardProps) {
  const blocker = useBlocker(active)
  if (blocker.state !== 'blocked') return null
  return <>{confirm({ proceed: () => blocker.proceed(), stay: () => blocker.reset() })}</>
}

/**
 * Chặn mọi đường rời màn hình khi còn nội dung đang nhập: đóng tab, tải lại, và đổi trang trong app
 * (liên kết, nút Quay lại của trình duyệt). Không có nghiệp vụ; hộp xác nhận do màn hình đưa vào.
 */
export function LeaveGuard({ active, confirm }: LeaveGuardProps) {
  // `useBlocker` chỉ chạy trong router có dữ liệu (app thật); test dựng router thường thì bỏ qua phần này.
  const hasDataRouter = useContext(UNSAFE_DataRouterContext) !== null
  useEffect(() => {
    if (!active) return
    const warn = (event: BeforeUnloadEvent) => { event.preventDefault() }
    window.addEventListener('beforeunload', warn)
    return () => window.removeEventListener('beforeunload', warn)
  }, [active])
  return hasDataRouter ? <RouteBlock active={active} confirm={confirm} /> : null
}
