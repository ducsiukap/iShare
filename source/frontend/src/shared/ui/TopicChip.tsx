import { useTranslation } from 'react-i18next'
import { Icon } from './Icon'
import { Anchor } from './Link'

export interface TopicChipProps {
  name: string
  /** Đích liên kết (thường `/search?topic={id}`); không có thì hiện tĩnh. */
  href?: string
  /** Gợi ý của AI: viền nét đứt, bấm để thêm. */
  onSuggest?: () => void
  /** Chủ đề do AI gợi ý và đã chọn sẵn trong TagInput: dấu "· gợi ý" (FR-M05-02.03). */
  suggested?: boolean
  /** Trong TagInput / chip bộ lọc: nút gỡ. */
  onRemove?: () => void
  /** Nhãn nút gỡ khi khác mặc định (ví dụ "Gỡ bộ lọc Chủ đề …"). */
  removeLabel?: string
}

/** TopicChip (UI-KIT 4.1): chip Chủ đề, nền nhấn nhạt để phân biệt với Tag. */
export function TopicChip({ name, href, suggested = false, onSuggest, onRemove, removeLabel }: TopicChipProps) {
  const { t } = useTranslation()
  if (onSuggest) {
    return (
      <button type="button" className="is-topic is-topic--suggest" aria-label={t('ui.topic.add', { name })} onClick={onSuggest}>
        <Icon name="add" size="xs" />
        {name}
      </button>
    )
  }
  if (onRemove) {
    return (
      <span className="is-topic">
        {name}
        {suggested ? <span className="is-tiny app-suggest-mark">{t('ui.topic.suggestedMark')}</span> : null}
        <button type="button" className="is-tag__x" aria-label={removeLabel ?? t('ui.topic.remove', { name })} onClick={onRemove}>
          <Icon name="close" size="xs" />
        </button>
      </span>
    )
  }
  if (href) {
    return (
      <Anchor className="is-topic" href={href}>
        {name}
      </Anchor>
    )
  }
  return <span className="is-topic">{name}</span>
}
