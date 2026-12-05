import { useTranslation } from 'react-i18next'

export interface TocItem {
  id: string
  label: string
}

export interface TableOfContentsProps {
  items: TocItem[]
  current?: string
}

/** TableOfContents (UI-KIT 4.8): mục lục bài, mỗi mục là liên kết tới tiêu đề trong bài. */
export function TableOfContents({ items, current }: TableOfContentsProps) {
  const { t } = useTranslation()
  if (items.length === 0) return null
  return (
    <div className="is-card is-card--compact is-col">
      <h2 className="is-label">{t('ui.toc.title')}</h2>
      <nav aria-label={t('ui.toc.title')}>
        <ol className="is-toc">
          {items.map((item) => (
            <li key={item.id}>
              <a href={`#${item.id}`} aria-current={item.id === current ? 'true' : undefined}>
                {item.label}
              </a>
            </li>
          ))}
        </ol>
      </nav>
    </div>
  )
}
