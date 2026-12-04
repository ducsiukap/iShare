import { useId, useState, type ReactNode, type Ref } from 'react'
import { cx } from '@/shared/format'
import { optionId, useComboboxKeys, type ComboOption } from './useComboboxKeys'

export interface ComboboxListProps {
  id: string
  label: string
  options: ComboOption[]
  activeIndex: number
  onSelect: (option: ComboOption) => void
  onHover?: (index: number) => void
  /** "Không có gợi ý cho …". */
  emptyText?: ReactNode
  /** Đầu danh sách (ví dụ "Tìm kiếm gần đây" + "Xóa toàn bộ"). */
  head?: ReactNode
}

/** Danh sách gợi ý của mẫu combobox ARIA: `role="listbox"`, mục `role="option"` với `aria-selected`. */
export function ComboboxList({ id, label, options, activeIndex, onSelect, onHover, emptyText, head }: ComboboxListProps) {
  return (
    <div className="is-pop" id={id} role="listbox" aria-label={label}>
      {head ? <div className="is-pop__head">{head}</div> : null}
      {options.length === 0 && emptyText ? <div className="is-pop__empty">{emptyText}</div> : null}
      {options.map((option, i) => (
        <div key={option.id}>
          {option.group ? <div className="is-pop__group">{option.group}</div> : null}
          <div
            id={optionId(id, i)}
            className={cx('is-opt', i === activeIndex && 'is-active')}
            role="option"
            aria-selected={i === activeIndex}
            onMouseDown={(e) => e.preventDefault()}
            onMouseEnter={() => onHover?.(i)}
            onClick={() => onSelect(option)}
          >
            {option.leading ? <span className="is-opt__ic">{option.leading}</span> : null}
            <span className="is-opt__main">
              {option.label}
              {option.sub ? <div className="is-opt__sub">{option.sub}</div> : null}
            </span>
          </div>
        </div>
      ))}
    </div>
  )
}

export interface ComboboxProps {
  /** Nhãn của ô (luôn có; `hideLabel` để chỉ cho trình đọc màn hình). */
  label: string
  hideLabel?: boolean
  value: string
  onInputChange: (value: string) => void
  /** Có thể tải theo chữ gõ (feature gọi API rồi truyền vào). */
  options: ComboOption[]
  onSelect: (option: ComboOption) => void
  /** Cho tạo mới từ chữ gõ (Tag mới) — Enter khi không trỏ lựa chọn nào. */
  onCreate?: (text: string) => void
  emptyText?: ReactNode
  placeholder?: string
  ref?: Ref<HTMLInputElement>
}

/** Combobox (UI-KIT 4.4): ô gõ + danh sách gợi ý theo mẫu combobox ARIA; Esc đóng. */
export function Combobox({ label, hideLabel = false, value, onInputChange, options, onSelect, onCreate, emptyText, placeholder, ref }: ComboboxProps) {
  const inputId = useId()
  const [open, setOpen] = useState(false)
  const keys = useComboboxKeys(options, {
    onSelect: (o) => {
      onSelect(o)
      setOpen(false)
    },
    onEnterText: onCreate && value.trim() ? () => onCreate(value.trim()) : undefined,
    onClose: () => setOpen(false),
  })
  const showList = open && (options.length > 0 || (!!emptyText && value.trim() !== ''))
  return (
    <div className="is-field app-combo">
      <label className={hideLabel ? 'is-sr' : 'is-field__label'} htmlFor={inputId}>
        {label}
      </label>
      <input
        ref={ref}
        id={inputId}
        className="is-input"
        value={value}
        placeholder={placeholder}
        autoComplete="off"
        role="combobox"
        aria-expanded={showList}
        aria-controls={keys.listId}
        aria-activedescendant={keys.activeDescendant}
        onChange={(e) => {
          onInputChange(e.target.value)
          setOpen(true)
          keys.setActiveIndex(-1)
        }}
        onFocus={() => setOpen(true)}
        onBlur={() => setOpen(false)}
        onKeyDown={keys.onKeyDown}
      />
      {showList ? (
        <div className="app-search-pop">
          <ComboboxList
            id={keys.listId}
            label={label}
            options={options}
            activeIndex={keys.activeIndex}
            onHover={keys.setActiveIndex}
            emptyText={emptyText}
            onSelect={(o) => {
              onSelect(o)
              setOpen(false)
            }}
          />
        </div>
      ) : null}
    </div>
  )
}
