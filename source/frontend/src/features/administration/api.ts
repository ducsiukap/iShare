import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { apiFetch } from '@/shared/api'
import type { BannerView } from './types'

/** Hàm gọi API + hook của feature `administration` (ARCH-001 §7.5.7). Base mới có phần banner toàn trang. */

export const bannerKeys = {
  current: ['administration', 'banner', 'current'] as const,
}

/** `GET /banners/current` — `null` khi không có banner (hoặc người xem đã đóng). */
export function getCurrentBanner(): Promise<BannerView | null> {
  return apiFetch<BannerView | null>('/banners/current').then((b) => b ?? null)
}

export function dismissBanner(id: number): Promise<void> {
  return apiFetch<void>(`/banners/${id}/dismiss`, { method: 'POST' })
}

export function useCurrentBanner() {
  return useQuery({ queryKey: bannerKeys.current, queryFn: getCurrentBanner, staleTime: 5 * 60_000 })
}

export function useDismissBannerMutation() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: dismissBanner,
    onSuccess: () => queryClient.setQueryData(bannerKeys.current, null),
  })
}
