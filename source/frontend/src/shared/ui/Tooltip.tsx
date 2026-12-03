import type { ReactElement, ReactNode } from 'react'
import { Tooltip as BaseTooltip } from '@base-ui/react/tooltip'

export interface TooltipProps {
  /** Chữ ngắn, không chứa nội dung tương tác. */
  content: string
  /** Phần tử kích hoạt — phải nhận ref và props (Button, IconButton…). */
  children: ReactElement
}

/** Bọc ở gốc app để các tooltip dùng chung độ trễ. */
export function TooltipProvider({ children }: { children: ReactNode }) {
  return <BaseTooltip.Provider delay={500}>{children}</BaseTooltip.Provider>
}

/** Tooltip (UI-KIT 4.8): hiện khi rê chuột và khi focus; `role="tooltip"` nối bằng `aria-describedby`. */
export function Tooltip({ content, children }: TooltipProps) {
  return (
    <BaseTooltip.Root>
      <BaseTooltip.Trigger render={children} />
      <BaseTooltip.Portal>
        <BaseTooltip.Positioner className="app-layer" sideOffset={6}>
          <BaseTooltip.Popup className="is-tip">{content}</BaseTooltip.Popup>
        </BaseTooltip.Positioner>
      </BaseTooltip.Portal>
    </BaseTooltip.Root>
  )
}
