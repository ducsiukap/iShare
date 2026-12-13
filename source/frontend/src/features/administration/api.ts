import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { apiFetch, type PagedResult } from '@/shared/api'
import { getSession, useSession } from '@/shared/auth'
import { handlesCaseError, reportForm } from './model'
import type {
  BanCommandKind, BannerView, BanResult, CaseRow, CaseView, ClaimResult, ConclusionResult, QueueFilter, ReportConclusion,
  ReportReason, ReportReceipt, UserSanctionsView, WarningResult,
} from './types'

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

// ---- M08: hàng chờ và xử lý vụ báo cáo (ARCH-001 §7.5.7) ----

export const reportKeys = {
  all: ['administration', 'reportCases'] as const,
  list: (filter: QueueFilter, page: number) => ['administration', 'reportCases', filter, page] as const,
  detail: (caseId: number) => ['administration', 'reportCase', caseId] as const,
}

export const getReportCases = (filter: QueueFilter, page: number) =>
  apiFetch<PagedResult<CaseRow>>('/mod/reports', { query: { targetType: filter.targetType, page, size: 20 }, handles: handlesCaseError })
export const getReportCase = (caseId: number) =>
  apiFetch<CaseView>(`/mod/reports/${caseId}`, { handles: handlesCaseError })
export const claimCase = (caseId: number) =>
  apiFetch<ClaimResult>(`/mod/reports/${caseId}/claim`, { method: 'POST', handles: handlesCaseError })
export const warnInCase = (caseId: number, userId: number, reason: string) =>
  apiFetch<WarningResult>(`/mod/reports/${caseId}/warnings`, { method: 'POST', body: { userId, reason }, handles: handlesCaseError })
export const banInCase = (caseId: number, kind: BanCommandKind, reason: string) =>
  apiFetch<BanResult>(`/mod/reports/${caseId}/bans`, { method: 'POST', body: { kind, reason }, handles: handlesCaseError })
export const concludeCase = (caseId: number, conclusion: ReportConclusion, reason: string) =>
  apiFetch<ConclusionResult>(`/mod/reports/${caseId}/conclude`, { method: 'POST', body: { conclusion, reason }, handles: handlesCaseError })
export const submitReport = (targetId: number, reason: ReportReason, description: string | null, evidences: File[]) =>
  apiFetch<ReportReceipt>('/reports', { method: 'POST', body: reportForm(targetId, reason, description, evidences), handles: handlesCaseError })

/** Hàng chờ: đổi lọc đặt lại trang 0 ở trang; tự làm mới để vụ hết giữ hiện lại là chưa ai giữ. */
export function useReportCases(filter: QueueFilter, page: number) {
  return useQuery({
    queryKey: reportKeys.list(filter, page),
    queryFn: () => getReportCases(filter, page),
    refetchInterval: 60_000,
  })
}

export function useReportCase(caseId: number) {
  return useQuery({ queryKey: reportKeys.detail(caseId), queryFn: () => getReportCase(caseId), staleTime: 0 })
}

/** Sau mọi lệnh hoặc lỗi 409: tải lại vụ và hàng chờ. */
export function useRefreshCase(caseId: number) {
  const qc = useQueryClient()
  return () => Promise.all([
    qc.invalidateQueries({ queryKey: reportKeys.detail(caseId) }),
    qc.invalidateQueries({ queryKey: reportKeys.all }),
  ])
}

export function useClaimMutation(caseId: number) {
  const refresh = useRefreshCase(caseId)
  return useMutation({ mutationFn: () => claimCase(caseId), onSettled: refresh })
}

export function useWarnMutation(caseId: number) {
  const refresh = useRefreshCase(caseId)
  return useMutation({ mutationFn: (v: { userId: number; reason: string }) => warnInCase(caseId, v.userId, v.reason), onSettled: refresh })
}

export function useBanMutation(caseId: number) {
  const refresh = useRefreshCase(caseId)
  return useMutation({ mutationFn: (v: { kind: BanCommandKind; reason: string }) => banInCase(caseId, v.kind, v.reason), onSettled: refresh })
}

export function useConcludeMutation(caseId: number) {
  const refresh = useRefreshCase(caseId)
  return useMutation({ mutationFn: (v: { conclusion: ReportConclusion; reason: string }) => concludeCase(caseId, v.conclusion, v.reason), onSettled: refresh })
}

export function useSubmitReportMutation() {
  return useMutation({
    mutationFn: (v: { targetId: number; reason: ReportReason; description: string | null; evidences: File[] }) =>
      submitReport(v.targetId, v.reason, v.description, v.evidences),
  })
}

export const sanctionKeys = {
  detail: (userId: number) => ['administration', 'userSanctions', userId] as const,
}

export const getUserSanctions = (userId: number) => apiFetch<UserSanctionsView>(`/mod/users/${userId}`)

export function useUserSanctions(userId: number) {
  return useQuery({ queryKey: sanctionKeys.detail(userId), queryFn: () => getUserSanctions(userId), enabled: userId > 0 })
}
