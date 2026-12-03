import type { AnchorHTMLAttributes, ReactNode } from 'react'
import { Link as RouterLink } from 'react-router'
import { cx } from '@/shared/format'
import { isInternalHref } from './utils'

export interface AnchorProps extends AnchorHTMLAttributes<HTMLAnchorElement> {
  href: string
}

/** `<a>` dùng chung: tự chọn RouterLink cho đường dẫn nội bộ. Không mang class nào. */
export function Anchor({ href, children, ...rest }: AnchorProps) {
  if (isInternalHref(href)) {
    return (
      <RouterLink to={href} {...rest}>
        {children}
      </RouterLink>
    )
  }
  return (
    <a href={href} {...rest}>
      {children}
    </a>
  )
}

export interface LinkProps extends Omit<AnchorHTMLAttributes<HTMLAnchorElement>, 'href'> {
  href: string
  /** `--quiet`: tên người, tiêu đề bài trong danh sách (không gạch chân). */
  quiet?: boolean
  children: ReactNode
}

/** Link (UI-KIT 4.3): liên kết chữ; trong đoạn văn luôn gạch chân. */
export function Link({ href, quiet = false, className, children, ...rest }: LinkProps) {
  return (
    <Anchor href={href} className={cx('is-link', quiet && 'is-link--quiet', className)} {...rest}>
      {children}
    </Anchor>
  )
}
