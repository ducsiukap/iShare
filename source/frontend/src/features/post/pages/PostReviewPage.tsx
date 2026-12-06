import { PlaceholderPage } from '@/app/pages/PlaceholderPage'

/**
 * SCR-M03-02 `review` — /p/:id/review (H22): tác giả xem lại bài của mình chỉ đọc, mở từ thông báo xử lý hoặc từ khiếu
 * nại, kể cả khi bài đã xóa hẳn (`review-deleted`); không có thanh thao tác, không lộ người báo cáo.
 * Trang tạm của base: thay bằng màn hình thật khi làm feature `post`.
 */
export default function PostReviewPage() {
  return <PlaceholderPage screen="SCR-M03-02" variant="three" />
}
