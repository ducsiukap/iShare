import { useId, useState, type FormEvent, type KeyboardEvent, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Icon } from './Icon'
import { IconButton } from './IconButton'

export interface SearchFieldProps {
  /** Giá trị ban đầu (ví dụ `q` hiện tại trên URL). */
  defaultValue?: string
  placeholder?: string
  /** Nhãn cho trình đọc màn hình; mặc định "Tìm kiếm". */
  label?: string
  /** Gửi tìm kiếm — thường đi tới `/search?q=`. */
  onSubmit: (q: string) => void
  /** Gõ chữ — để feature `discovery` tải gợi ý (SCR-M06-01). */
  onQueryChange?: (q: string) => void
  /** Ô gợi ý nổi dưới ô (do feature render, mẫu combobox). Có thì ô mang `role="combobox"`. */
  suggestions?: ReactNode
  suggestionsId?: string
  suggestionsOpen?: boolean
  /** Phím ↑/↓/Enter/Esc khi đang mở gợi ý — feature tự xử lý. */
  onInputKeyDown?: (e: KeyboardEvent<HTMLInputElement>) => void
  activeDescendant?: string
}

/** SearchField (UI-KIT 4.4): ô tìm kiếm trên thanh trên cùng, bo tròn hai đầu, tối đa 560px. */
export function SearchField({
  defaultValue = '',
  placeholder,
  label,
  onSubmit,
  onQueryChange,
  suggestions,
  suggestionsId,
  suggestionsOpen = false,
  onInputKeyDown,
  activeDescendant,
}: SearchFieldProps) {
  const { t } = useTranslation()
  const id = useId()
  const [value, setValue] = useState(defaultValue)

  function submit(e: FormEvent) {
    e.preventDefault()
    const q = value.trim()
    if (q) onSubmit(q)
  }

  function change(next: string) {
    setValue(next)
    onQueryChange?.(next)
  }

  return (
    <form role="search" className="is-search" onSubmit={submit}>
      <label className="is-sr" htmlFor={id}>
        {label ?? t('ui.search.label')}
      </label>
      <Icon name="search" size="sm" />
      <input
        id={id}
        type="search"
        value={value}
        placeholder={placeholder ?? t('ui.search.placeholder')}
        autoComplete="off"
        role={suggestions !== undefined ? 'combobox' : undefined}
        aria-expanded={suggestions !== undefined ? suggestionsOpen : undefined}
        aria-controls={suggestions !== undefined ? suggestionsId : undefined}
        aria-activedescendant={activeDescendant}
        onChange={(e) => change(e.target.value)}
        onKeyDown={onInputKeyDown}
      />
      {value ? (
        <span className="is-search__clear">
          <IconButton icon="close" size="sm" label={t('ui.search.clear')} onClick={() => change('')} />
        </span>
      ) : null}
      {suggestionsOpen ? <div className="app-search-pop">{suggestions}</div> : null}
    </form>
  )
}
