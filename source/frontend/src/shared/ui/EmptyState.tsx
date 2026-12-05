import type { ReactNode } from 'react'
import { Icon, type IconName } from './Icon'

export interface EmptyStateProps {
  /** Icon trung tính. */
  icon: IconName
  title: ReactNode
  description?: ReactNode
  /** Tối đa hai nút chữ (`Button variant="text-primary" | "text"`). */
  actions?: ReactNode
  /** Cấp tiêu đề theo ngữ cảnh (QF-17): 2 khi nằm ngay dưới `h1`, 3 trong một mục có `h2`. */
  headingLevel?: 2 | 3
}

/** EmptyState (UI-KIT 4.9): màn trống nói việc tiếp theo, không xin lỗi. */
export function EmptyState({ icon, title, description, actions, headingLevel = 3 }: EmptyStateProps) {
  const H = headingLevel === 2 ? 'h2' : 'h3'
  return (
    <div className="is-empty">
      <Icon name={icon} className="is-empty__ic" />
      <H className="is-empty__title">{title}</H>
      {description ? <p className="is-empty__text">{description}</p> : null}
      {actions ? <div className="is-empty__acts">{actions}</div> : null}
    </div>
  )
}
