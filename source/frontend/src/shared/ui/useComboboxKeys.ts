import { useId, useState, type KeyboardEvent, type ReactNode } from 'react'

export interface ComboOption {
  id: string
  label: ReactNode
  /** Dòng phụ (@username · Lớp 11, "Có bài khớp …"). */
  sub?: ReactNode
  /** Icon hoặc Avatar đầu dòng. */
  leading?: ReactNode
  /** Tiêu đề nhóm (Người dùng, Tag, Chủ đề) — đặt ở mục đầu của nhóm. */
  group?: string
}

/** Id của một lựa chọn — dùng cho `aria-activedescendant`. */
export function optionId(listId: string, index: number) {
  return `${listId}-opt-${index}`
}

/**
 * Logic bàn phím của combobox: ↑/↓ chọn, Enter dùng lựa chọn đang trỏ (hoặc gửi chữ đang gõ), Esc đóng.
 * Dùng chung cho Combobox, TagInput và ô tìm kiếm có gợi ý (SCR-M06-01).
 */
export function useComboboxKeys(options: ComboOption[], handlers: { onSelect: (o: ComboOption) => void; onEnterText?: () => void; onClose: () => void }) {
  const [activeIndex, setActiveIndex] = useState(-1)
  const listId = useId()
  function onKeyDown(e: KeyboardEvent<HTMLInputElement>) {
    if (e.key === 'ArrowDown') {
      e.preventDefault()
      setActiveIndex((i) => (options.length ? (i + 1) % options.length : -1))
    } else if (e.key === 'ArrowUp') {
      e.preventDefault()
      setActiveIndex((i) => (options.length ? (i - 1 + options.length) % options.length : -1))
    } else if (e.key === 'Enter') {
      if (activeIndex >= 0 && options[activeIndex]) {
        e.preventDefault()
        handlers.onSelect(options[activeIndex])
        setActiveIndex(-1)
      } else if (handlers.onEnterText) {
        e.preventDefault()
        handlers.onEnterText()
      }
    } else if (e.key === 'Escape') {
      handlers.onClose()
      setActiveIndex(-1)
    }
  }
  return {
    listId,
    activeIndex,
    setActiveIndex,
    onKeyDown,
    activeDescendant: activeIndex >= 0 ? optionId(listId, activeIndex) : undefined,
  }
}

