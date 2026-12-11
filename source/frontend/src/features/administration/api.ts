import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { apiFetch } from '@/shared/api'
import { getSession, useSession } from '@/shared/auth'
import type { BannerView } from './types'

/** Hàm gọi API + hook của feature `administration` (ARCH-001 §7.5.7). Base mới có phần banner toàn trang. */

export const bannerKeys = {
  current: ['administration', 'banner', 'current'] as const,
  scoped: (epoch: string | null) => ['administration', 'banner', 'current', epoch] as const,
}

/** `GET /banners/current` — `null` khi không có banner (hoặc người xem đã đóng). */
export function getCurrentBanner(): Promise<BannerView | null> {
  return apiFetch<BannerView | null>('/banners/current', { auth: getSession().status === 'ready' ? 'session' : 'none' }).then((b) => b ?? null)
}

export function dismissBanner(id: number): Promise<void> {
  return apiFetch<void>(`/banners/${id}/dismiss`, { method: 'POST' })
}

export function useCurrentBanner() {
  const { epoch, status } = useSession()
  return useQuery({ queryKey: bannerKeys.scoped(epoch), queryFn: getCurrentBanner, staleTime: 5 * 60_000, enabled: status === 'ready' || status === 'guest' })
}

export function useDismissBannerMutation() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: dismissBanner,
    onMutate: () => ({ epoch: getSession().epoch }),
    onSuccess: (_data, _id, context) => {
      if (context?.epoch === getSession().epoch) queryClient.setQueryData(bannerKeys.scoped(context.epoch), null)
    },
  })
}

export const getCurrentBan = (signal?: AbortSignal) => apiFetch<import('./types').BanAccessView>('/me/ban', { signal })
