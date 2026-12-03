import { useId, type ReactNode } from 'react'
import { cx } from '@/shared/format'

export interface SectionCardProps {
  title?: ReactNode
  /** Cấp tiêu đề theo ngữ cảnh (QF-17); mặc định `h2`. */
  headingLevel?: 2 | 3
  /** Padding nhỏ ở cột phụ; tiêu đề cỡ nhãn. */
  compact?: boolean
  children: ReactNode
  className?: string
}

/** SectionCard (UI-KIT 4.8): khối có tiêu đề là `<section aria-labelledby>`, không tiêu đề là `<div>`. */
export function SectionCard({ title, headingLevel = 2, compact = false, children, className }: SectionCardProps) {
  const id = useId()
  const classes = cx('is-card is-col', compact && 'is-card--compact', className)
  if (!title) return <div className={classes}>{children}</div>
  const H = headingLevel === 2 ? 'h2' : 'h3'
  return (
    <section className={classes} aria-labelledby={id}>
      <H className={compact ? 'is-label' : 'is-h2'} id={id}>
        {title}
      </H>
      {children}
    </section>
  )
}
