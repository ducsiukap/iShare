import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Button } from './Button'
import { Tag } from './Tag'
import { TopicChip } from './TopicChip'

export interface ActiveFilter {
  key: string
  label: string
  /** topic: chip Chủ đề; tag: chip Tag (không kèm #); plain: chip Chủ đề kiểu thường. */
  kind?: 'topic' | 'tag' | 'plain'
}

export interface FilterBarProps {
  /** Nhãn của nhóm bộ lọc. */
  label: string
  /** Select, SegmentedControl, Checkbox… mỗi bộ lọc có nhãn. */
  children: ReactNode
  /** Chip bộ lọc đang áp dụng, có nút gỡ. */
  active?: ActiveFilter[]
  onRemove?: (key: string) => void
  onClear?: () => void
  /** "· 37 kết quả" — đọc qua `aria-live`. */
  resultText?: string
}

/** FilterBar (UI-KIT 4.7): bộ lọc của hàng chờ, nhật ký, kết quả tìm kiếm. */
export function FilterBar({ label, children, active = [], onRemove, onClear, resultText }: FilterBarProps) {
  const { t } = useTranslation()
  return (
    <div className="is-col">
      <div className="is-filters" role="group" aria-label={label}>
        {children}
        {onClear ? (
          <Button variant="ghost" size="sm" onClick={onClear}>
            {t('ui.filter.clear')}
          </Button>
        ) : null}
      </div>
      {active.length > 0 || resultText ? (
        <div className="is-row">
          {active.length > 0 ? <span className="is-tiny is-muted">{t('ui.filter.active')}</span> : null}
          {active.map((f) =>
            f.kind === 'tag' ? (
              <Tag key={f.key} name={f.label} onRemove={onRemove ? () => onRemove(f.key) : undefined} />
            ) : (
              <TopicChip
                key={f.key}
                name={f.label}
                onRemove={onRemove ? () => onRemove(f.key) : undefined}
                removeLabel={t('ui.filter.remove', { name: f.label })}
              />
            ),
          )}
          {resultText ? (
            <span className="is-tiny is-muted" aria-live="polite">
              {resultText}
            </span>
          ) : null}
        </div>
      ) : null}
    </div>
  )
}
