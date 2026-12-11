import { QueryClient } from '@tanstack/react-query'
import { ApiError } from '@/shared/api'
import { authCoordinator } from '@/shared/authCoordinator'

/** Cache dữ liệu server (TanStack Query). Không thử lại lỗi 4xx; lỗi mạng/5xx thử lại một lần. */
export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      refetchOnWindowFocus: false,
      retry: (failureCount, error) => {
        if (error instanceof ApiError && error.status >= 400 && error.status < 500) return false
        return failureCount < 1
      },
    },
    mutations: { retry: false },
  },
})

// Independent cleanup steps: a cancellation failure cannot prevent private cache removal.
authCoordinator.registerCleanup(() => { void queryClient.cancelQueries().catch(() => undefined) })
authCoordinator.registerCleanup(() => { queryClient.clear() })
