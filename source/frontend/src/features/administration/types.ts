/** Kiểu dữ liệu của feature `administration` — bám record DTO backend (ARCH-001 §6.11). */

/** Banner toàn trang đang hiện (SCR-SHARED-02, SCR-M10-05). Trường chốt theo `BannerView` của backend. */
export interface BannerView {
  id: number
  /** Văn bản thuần ≤200 ký tự. */
  content: string
}

/** Current-self ban only; submission remains the Administration appeal owner's responsibility. */
export interface BanAccessView { banId: number; reason: string; kind: 'TEMPORARY' | 'PERMANENT'; startedAt: string; endsAt: string | null; appealDeadline: string; appealable: boolean; appealStatus: 'NONE' | 'PENDING' | 'REJECTED'; appealReason: string | null; serverNow: string }
