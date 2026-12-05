import { Toast as BaseToast } from '@base-ui/react/toast'

export type ToastTone = 'success' | 'info' | 'warning' | 'danger'

/** Bộ quản lý toast dùng chung — gọi được cả ngoài React (ví dụ khi gặp RATE_LIMITED). */
export const toastManager = BaseToast.createToastManager()

export interface ShowToastOptions {
  message: string
  tone?: ToastTone
  /** Một nút, ví dụ "Thử lại". */
  action?: { label: string; onClick: () => void }
  /** Mili giây trước khi tự ẩn; lỗi (`danger`) mặc định không tự ẩn (UI-KIT Toast). */
  timeout?: number
}

/** Hiện toast góc dưới trái sau một thao tác của người dùng (UI-KIT 4.9 Toast). */
export function showToast({ message, tone = 'success', action, timeout }: ShowToastOptions): string {
  return toastManager.add({
    description: message,
    type: tone,
    priority: tone === 'danger' ? 'high' : 'low',
    timeout: timeout ?? (tone === 'danger' ? 0 : 5000),
    actionProps: action ? { children: action.label, onClick: action.onClick } : undefined,
  })
}
