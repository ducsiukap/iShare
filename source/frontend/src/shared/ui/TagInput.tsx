import { useId, useState, type KeyboardEvent, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { ComboboxList } from './Combobox'
import { useComboboxKeys, type ComboOption } from './useComboboxKeys'
import { Button } from './Button'
import { Icon } from './Icon'
import { Tag } from './Tag'
import { TopicChip } from './TopicChip'

/** Trạng thái gợi ý Chủ đề của AI (FR-M05-02, SCR-M03-01 `topic-*`). */
export type TopicSuggestState = 'idle' | 'loading' | 'suggested' | 'too-short' | 'stale' | 'rate-limited' | 'error'

export interface TagInputProps {
  /** tag: Tag tự do (≤5, tạo mới được); topic: Chủ đề trong danh mục (1–3). */
  kind: 'tag' | 'topic'
  label: string
  /** Giá trị đã chọn: tên Tag (không #) hoặc { id, name } của Chủ đề; `suggested`: Chủ đề AI gợi ý, đã chọn sẵn. */
  values: Array<{ id: string; name: string; suggested?: boolean }>
  max: number
  onAdd: (option: { id: string; name: string }) => void
  onRemove: (id: string) => void
  /** Gợi ý khi gõ (feature tải theo chữ gõ). */
  suggestions?: Array<{ id: string; name: string }>
  onQueryChange?: (query: string) => void
  /**
   * Chủ đề: nút "Gợi ý chủ đề" của AI — bỏ prop khi AI tắt. Gợi ý trả về (tối đa 3) được trang thêm sẵn vào `values`
   * với `suggested`; người viết bỏ chọn được. Dưới 20 từ thì từ chối; sửa chữ sau khi gợi ý thì `stale` (Gợi ý lại);
   * quá 10 lần/60 giây thì `rate-limited`.
   */
  ai?: { state: TopicSuggestState; onSuggest: () => void } | null
  /** Tag: tên đã gõ trùng Tag đang bị vô hiệu hóa — giữ như chữ thường, không thành chip (FR-M05-03.09, BR-M05-27). */
  disabledTags?: string[]
  hint?: ReactNode
  error?: ReactNode
  placeholder?: string
}

/**
 * TagInput (UI-KIT 4.4): chip đã chọn + ô gõ có gợi ý; Backspace ở ô trống gỡ chip cuối; Tag mới tạo bằng Enter.
 * Chip dài xuống dòng trong chip, không tràn ô.
 */
export function TagInput({ kind, label, values, max, onAdd, onRemove, suggestions = [], onQueryChange, ai, disabledTags = [], hint, error, placeholder }: TagInputProps) {
  const { t } = useTranslation()
  const labelId = useId()
  const [query, setQuery] = useState('')
  const [open, setOpen] = useState(false)
  const full = values.length >= max
  const taken = new Set(values.map((v) => v.id))
  const options: ComboOption[] = suggestions.filter((s) => !taken.has(s.id)).map((s) => ({ id: s.id, label: kind === 'tag' ? `#${s.name}` : s.name }))

  function add(option: { id: string; name: string }) {
    if (full || taken.has(option.id)) return
    onAdd(option)
    setQuery('')
    onQueryChange?.('')
  }

  const keys = useComboboxKeys(options, {
    onSelect: (o) => {
      const s = suggestions.find((x) => x.id === o.id)
      if (s) add(s)
    },
    onEnterText:
      kind === 'tag' && query.trim()
        ? () => {
            const name = query.trim().replace(/^#/, '')
            add({ id: name, name })
          }
        : undefined,
    onClose: () => setOpen(false),
  })

  function onKeyDown(e: KeyboardEvent<HTMLInputElement>) {
    if (e.key === 'Backspace' && query === '' && values.length > 0) {
      onRemove(values[values.length - 1].id)
      return
    }
    keys.onKeyDown(e)
  }

  return (
    <div className="is-field app-combo">
      <span className="is-field__label" id={labelId}>
        {label} <span className="is-field__opt">{t(kind === 'tag' ? 'ui.tagInput.maxTags' : 'ui.tagInput.topicRange', { max })}</span>
      </span>
      <div className="is-taginput" role="group" aria-labelledby={labelId} aria-invalid={error ? true : undefined}>
        {values.map((v) =>
          kind === 'tag' ? (
            <Tag key={v.id} name={v.name} onRemove={() => onRemove(v.id)} />
          ) : (
            <TopicChip key={v.id} name={v.name} suggested={v.suggested} onRemove={() => onRemove(v.id)} />
          ),
        )}
        {kind === 'tag'
          ? disabledTags.map((name) => (
              <span key={name} className="is-small is-muted">
                #{name}
              </span>
            ))
          : null}
        {full ? null : (
          <input
            aria-label={t(kind === 'tag' ? 'ui.tagInput.addTag' : 'ui.tagInput.addTopic')}
            placeholder={placeholder}
            value={query}
            role="combobox"
            aria-expanded={open && options.length > 0}
            aria-controls={keys.listId}
            aria-activedescendant={keys.activeDescendant}
            onChange={(e) => {
              setQuery(e.target.value)
              onQueryChange?.(e.target.value)
              setOpen(true)
            }}
            onFocus={() => setOpen(true)}
            onBlur={() => setOpen(false)}
            onKeyDown={onKeyDown}
          />
        )}
      </div>
      {open && options.length > 0 ? (
        <div className="app-search-pop">
          <ComboboxList id={keys.listId} label={label} options={options} activeIndex={keys.activeIndex} onHover={keys.setActiveIndex} onSelect={(o) => {
              const s = suggestions.find((x) => x.id === o.id)
              if (s) add(s)
            }} />
        </div>
      ) : null}
      {kind === 'topic' && ai && (ai.state === 'suggested' || ai.state === 'stale') ? (
        <p className="is-field__hint">{t(ai.state === 'suggested' ? 'ui.tagInput.aiSuggested' : 'ui.tagInput.aiStale')}</p>
      ) : null}
      {kind === 'topic' && ai && ai.state !== 'suggested' && !full ? (
        <div>
          <Button variant="ghost" size="sm" busy={ai.state === 'loading'} onClick={ai.onSuggest}>
            {t(ai.state === 'stale' ? 'ui.tagInput.aiRetry' : 'ui.tagInput.aiSuggest')}
          </Button>
        </div>
      ) : null}
      {kind === 'topic' && ai && (ai.state === 'too-short' || ai.state === 'rate-limited' || ai.state === 'error') ? (
        <p className="is-field__error" role="status">
          <Icon name="error" size="xs" />
          {t(`ui.tagInput.ai_${ai.state.replace('-', '_')}`)}
        </p>
      ) : null}
      {error ? (
        <p className="is-field__error">
          <Icon name="error" size="xs" />
          {error}
        </p>
      ) : hint ? (
        <p className="is-field__hint">{hint}</p>
      ) : null}
    </div>
  )
}
