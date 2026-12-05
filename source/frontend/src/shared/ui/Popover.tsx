import type { CSSProperties, ReactElement, ReactNode } from 'react'
import { Popover as BasePopover } from '@base-ui/react/popover'

export interface PopoverProps {
  /** Nút mở (có `aria-expanded` do Base UI gắn). */
  trigger: ReactElement
  title?: ReactNode
  /** Nút ở đầu ngăn, cạnh tiêu đề (ví dụ "Đánh dấu tất cả đã đọc"). */
  headAction?: ReactNode
  children: ReactNode
  footer?: ReactNode
  open?: boolean
  onOpenChange?: (open: boolean) => void
  /** Bề rộng ngăn (CSS, ví dụ `'420px'`). */
  width?: string
  align?: 'start' | 'center' | 'end'
}

/** Popover (UI-KIT 4.8): ngăn nổi (ngăn thông báo SCR-M07-01, lời mời đăng nhập của Guest); Esc đóng. */
export function Popover({ trigger, title, headAction, children, footer, open, onOpenChange, width, align = 'end' }: PopoverProps) {
  const style: CSSProperties | undefined = width ? { width } : undefined
  return (
    <BasePopover.Root open={open} onOpenChange={onOpenChange ? (next) => onOpenChange(next) : undefined}>
      <BasePopover.Trigger render={trigger} />
      <BasePopover.Portal>
        <BasePopover.Positioner className="app-layer" sideOffset={8} align={align}>
          <BasePopover.Popup className="is-pop" style={style}>
            {title ? (
              <div className="is-pop__head">
                <BasePopover.Title className="is-pop__title" render={<h3 />}>
                  {title}
                </BasePopover.Title>
                {headAction}
              </div>
            ) : null}
            {children}
            {footer ? <div className="is-pop__foot">{footer}</div> : null}
          </BasePopover.Popup>
        </BasePopover.Positioner>
      </BasePopover.Portal>
    </BasePopover.Root>
  )
}
