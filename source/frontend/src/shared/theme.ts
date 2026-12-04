import { useCallback, useSyncExternalStore } from 'react'

/**
 * Theme sáng/tối (DD-UI-15, ARCH-001 §7.6 và A-06): mặc định theo hệ điều hành; người dùng đổi thì lưu ở
 * localStorage của trình duyệt (không lưu ở backend). Script trong index.html đặt `data-theme` trước lần vẽ đầu —
 * khóa và giá trị phải khớp với tệp này.
 */
export type Theme = 'light' | 'dark'

const STORAGE_KEY = 'ishare.theme'
const CHANGE_EVENT = 'ishare:theme-change'
const darkQuery = window.matchMedia('(prefers-color-scheme: dark)')

function storedTheme(): Theme | null {
  try {
    const value = localStorage.getItem(STORAGE_KEY)
    return value === 'light' || value === 'dark' ? value : null
  } catch {
    return null
  }
}

export function getTheme(): Theme {
  return storedTheme() ?? (darkQuery.matches ? 'dark' : 'light')
}

export function setTheme(theme: Theme): void {
  try {
    localStorage.setItem(STORAGE_KEY, theme)
  } catch {
    // Trình duyệt chặn localStorage: vẫn đổi cho phiên hiện tại.
  }
  document.documentElement.setAttribute('data-theme', theme)
  window.dispatchEvent(new Event(CHANGE_EVENT))
}

function subscribe(onChange: () => void): () => void {
  const onSystemChange = () => {
    // Chỉ theo hệ điều hành khi người dùng chưa tự chọn.
    if (!storedTheme()) document.documentElement.setAttribute('data-theme', getTheme())
    onChange()
  }
  window.addEventListener(CHANGE_EVENT, onChange)
  darkQuery.addEventListener('change', onSystemChange)
  return () => {
    window.removeEventListener(CHANGE_EVENT, onChange)
    darkQuery.removeEventListener('change', onSystemChange)
  }
}

export function useTheme(): { theme: Theme; setTheme: (theme: Theme) => void; toggleTheme: () => void } {
  const theme = useSyncExternalStore(subscribe, getTheme)
  const toggleTheme = useCallback(() => setTheme(getTheme() === 'dark' ? 'light' : 'dark'), [])
  return { theme, setTheme, toggleTheme }
}
