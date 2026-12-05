import { PlaceholderPage } from '@/app/pages/PlaceholderPage'

export interface PolicyConsentGateProps {
  /** Gọi sau khi người dùng đồng ý phiên bản chính sách mới. */
  onAccepted: () => void
}

/**
 * SCR-M01-10 — chặn mọi trang tới khi người dùng đồng ý phiên bản chính sách mới (ARCH-001 §7.5.1).
 * Bản tạm của base: thay bằng màn hình thật (getCurrentPolicy, consentPolicy) khi làm feature `user`.
 */
export function PolicyConsentGate({ onAccepted: _onAccepted }: PolicyConsentGateProps) {
  return <PlaceholderPage screen="SCR-M01-10" variant="center" standalone />
}
