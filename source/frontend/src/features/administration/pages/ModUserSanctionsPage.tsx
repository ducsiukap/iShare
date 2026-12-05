import { PlaceholderPage } from '@/app/pages/PlaceholderPage'

/**
 * SCR-M08-07 — /mod/users/:id (H39): xử phạt người dùng — lệnh ban hiện hành với Gỡ ban trực tiếp (FR-M08-15.05), danh
 * sách cảnh cáo với Bỏ cảnh cáo AI (FR-M08-11). Không có mục trên thanh điều hướng (DD-UI-47); mở từ hộp "Người vi phạm"
 * của SCR-M08-03 và từ hồ sơ ở chế độ Mod.
 * Trang tạm của base: thay bằng màn hình thật khi làm feature `administration`.
 */
export default function ModUserSanctionsPage() {
  return <PlaceholderPage screen="SCR-M08-07" variant="admin" />
}
