import type { ReactNode } from 'react'

export interface PageHeaderProps {
  title: ReactNode
  subtitle?: ReactNode
  /** Nút hoặc bộ chọn bên phải. */
  actions?: ReactNode
  /** page: `h1` đầu trang (mỗi trang đúng một `h1`); section: `h2` đầu khu vực; block: `h2` nhỏ đầu khối. */
  level?: 'page' | 'section' | 'block'
}

/** PageHeader (UI-KIT 4.8). */
export function PageHeader({ title, subtitle, actions, level = 'page' }: PageHeaderProps) {
  const heading =
    level === 'page' ? <h1 className="is-h1">{title}</h1> : <h2 className={level === 'section' ? 'is-h2' : 'is-label'}>{title}</h2>
  return (
    <div className="is-pagehead" style={subtitle ? { alignItems: 'flex-end' } : undefined}>
      {subtitle ? (
        <div className="is-col app-gap-1">
          {heading}
          <p className="is-muted app-m-0">{subtitle}</p>
        </div>
      ) : (
        heading
      )}
      {actions}
    </div>
  )
}
