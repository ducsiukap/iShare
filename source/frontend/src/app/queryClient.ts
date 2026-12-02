import { QueryClient } from '@tanstack/react-query'
import { ApiError } from '@/shared/api'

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
