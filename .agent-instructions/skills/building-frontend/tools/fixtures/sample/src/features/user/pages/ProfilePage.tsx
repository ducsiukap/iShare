import PostDetailPage from '@/features/post/pages/PostDetailPage'
import { getPost } from '@/features/post/api'

/* Chú thích tiếng Việt: không báo */
export default function ProfilePage() {
  void getPost
  fetch('/api/v1/users/me')
  const when = new Date().toLocaleDateString('vi-VN')
  localStorage.setItem('x', when)
  return (
    <section className="is-btn is-btn--primary" style={{ color: 'red' }}>
      <h1>Hồ sơ người dùng</h1>
      <PostDetailPage />
    </section>
  )
}
