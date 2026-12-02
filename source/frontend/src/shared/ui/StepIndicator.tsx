import { useTranslation } from 'react-i18next'
import { cx } from '@/shared/format'

export interface StepIndicatorProps {
  /** Tên các bước, ví dụ ["Tài khoản", "Xác minh email", "Thiết lập hồ sơ"]. */
  steps: string[]
  /** Bước hiện tại, đếm từ 0. */
  current: number
  label: string
}

/** StepIndicator (UI-KIT 4.8): chữ "Bước 2 · …" nói rõ vị trí, không chỉ dựa vào màu. */
export function StepIndicator({ steps, current, label }: StepIndicatorProps) {
  const { t } = useTranslation()
  return (
    <ol className="is-steps" aria-label={label}>
      {steps.map((name, i) => (
        <li
          key={name}
          className={cx('is-step', i < current && 'is-step--done', i === current && 'is-step--current')}
          aria-current={i === current ? 'step' : undefined}
        >
          <span className="is-step__bar" />
          <span className="is-step__label">
            {t('ui.steps.item', { n: i + 1, name })}
            {i < current ? <span className="is-sr"> {t('ui.steps.done')}</span> : null}
          </span>
        </li>
      ))}
    </ol>
  )
}
