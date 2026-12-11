import { useQueryClient } from '@tanstack/react-query'
import { bannerKeys, useCurrentBanner, useDismissBannerMutation } from '@/features/administration/api'
import type { BannerView } from '@/features/administration/types'
import { useSseEvent } from '@/shared/sse'
import { useSession } from '@/shared/auth'
import { Banner } from '@/shared/ui'

/** SCR-SHARED-02 — banner toàn trang dưới thanh trên cùng; đổi ngay khi nhận SSE `banner.changed`. */
export function SiteBanner() {
  const queryClient = useQueryClient()
  const { epoch } = useSession()
  const { data: banner } = useCurrentBanner()
  const dismiss = useDismissBannerMutation()
  useSseEvent<BannerView | null>('banner.changed', (next) => queryClient.setQueryData(bannerKeys.scoped(epoch), next))
  if (!banner) return null
  return <Banner message={banner.content} onDismiss={() => dismiss.mutate(banner.id)} />
}
