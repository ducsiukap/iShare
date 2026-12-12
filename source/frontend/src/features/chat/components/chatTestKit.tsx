import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { MemoryRouter, Route, Routes } from 'react-router'
import type { MessageView } from '../types'

/** Dùng chung cho test của feature chat: cache mới, router nhỏ. Không phải mã chạy thật. */
export function wrap(ui: ReactNode, path = '/messages/101') {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false, staleTime: 0 }, mutations: { retry: false } } })
  return {
    client,
    ...{
      element: (
        <QueryClientProvider client={client}>
          <MemoryRouter initialEntries={[path]}>
            <Routes>
              <Route path="/messages/:id" element={ui} />
              <Route path="/messages" element={<p>inbox</p>} />
            </Routes>
          </MemoryRouter>
        </QueryClientProvider>
      ),
    },
  }
}

export const msg = (id: number, over: Partial<MessageView> = {}): MessageView => ({
  id, conversationId: 101, senderId: 2, senderDisplayName: 'Lan', senderAvatarUrl: null, senderState: 'active',
  content: `tin ${id}`, sentAt: '2026-12-06T03:01:00Z', recalled: false, receipt: null, ...over,
})
