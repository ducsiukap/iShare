import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
// Thứ tự nạp CSS theo UI-KIT §1: token → component → CSS riêng của app (chỉ dùng var(--…)).
import '@/shared/styles/tokens.vars.css'
import '@/shared/styles/components.css'
import '@/shared/styles/app.css'
import '@/shared/i18n'
import { bootstrapSession } from '@/shared/auth'
import { App } from '@/app/App'

// Mở app: lấy lại phiên từ cookie refresh (nếu có) — không chặn lần vẽ đầu; guard chờ khi trạng thái còn "loading".
void bootstrapSession()

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
