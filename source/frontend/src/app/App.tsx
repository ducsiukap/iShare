import { QueryClientProvider } from '@tanstack/react-query'
import { RouterProvider } from 'react-router'
import { SseProvider } from '@/shared/sse'
import { ToastHost, TooltipProvider } from '@/shared/ui'
import { queryClient } from './queryClient'
import { router } from './router'

/** Gốc ứng dụng (ARCH-001 §7.4): cache dữ liệu + luồng SSE + toast + tooltip + router. */
export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <SseProvider onReconnect={() => void queryClient.invalidateQueries()}>
        <ToastHost>
          <TooltipProvider>
            <RouterProvider router={router} />
          </TooltipProvider>
        </ToastHost>
      </SseProvider>
    </QueryClientProvider>
  )
}
