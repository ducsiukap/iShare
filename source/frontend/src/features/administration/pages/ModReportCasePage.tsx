import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useParams } from 'react-router'
import { ErrorPage } from '@/app/pages/ErrorPage'
import { ApiError } from '@/shared/api'
import { formatDateTime } from '@/shared/format'
import { tEnum } from '@/shared/i18n'
import { LeaveGuard } from '@/shared/LeaveGuard'
import { DescriptionList, InlineAlert, PageHeader, PageLayout, SectionCard, Skeleton, StatusLabel } from '@/shared/ui'
import { useBanMutation, useClaimMutation, useConcludeMutation, useReportCase, useRefreshCase, useWarnMutation } from '../api'
import { CaseActionLog } from '../components/CaseActionLog'
import { CaseActionPanel } from '../components/CaseActionPanel'
import { CaseDecisionDialog } from '../components/CaseDecisionDialog'
import { CaseHistoryTable } from '../components/CaseHistoryTable'
import { CaseReportsTable } from '../components/CaseReportsTable'
import { DiscardConfirm } from '../components/DiscardConfirm'
import { CaseTargetPreview } from '../components/CaseTargetPreview'
import { banRequestMarked, caseErrorKey, type CaseErrorKey } from '../model'
import type { DecisionDraft, DialogMode, DialogRequest } from '../types'

/** SCR-M08-03 — /mod/reports/:id. Chi tiết vụ báo cáo và khu thao tác của người giữ vụ (biến thể tài khoản). */
export default function ModReportCasePage() {
  const { t } = useTranslation()
  const params = useParams()
  const caseId = Number(params.id)
  const valid = Number.isInteger(caseId) && caseId > 0
  const query = useReportCase(valid ? caseId : 0)
  const refresh = useRefreshCase(caseId)
  const claim = useClaimMutation(caseId)
  const warn = useWarnMutation(caseId)
  const ban = useBanMutation(caseId)
  const conclude = useConcludeMutation(caseId)

  const [request, setRequest] = useState<DialogRequest | null>(null)
  const [dialogError, setDialogError] = useState<CaseErrorKey | null>(null)
  const [notice, setNotice] = useState<{ tone: 'success' | 'danger'; text: string } | null>(null)
  const submitting = warn.isPending || ban.isPending || conclude.isPending

  if (!valid) return <ErrorPage kind="not-found" />
  if (query.error instanceof ApiError && (query.error.status === 404 || query.error.status === 403)) {
    return <ErrorPage kind={query.error.status === 404 ? 'not-found' : 'forbidden'} />
  }
  const view = query.data
  if (!view) {
    return (
      <PageLayout variant="admin">
        {query.isError ? <InlineAlert tone="danger" title={t('administration.case.loadError')} /> : <><Skeleton /><Skeleton /><Skeleton /></>}
      </PageLayout>
    )
  }

  function failed(error: unknown, inDialog: boolean) {
    const key = caseErrorKey(error)
    // Trạng thái vụ đã đổi dưới chân người dùng (đã kết luận, mất quyền giữ): đóng hộp thoại, báo và tải lại.
    const stale = key === 'CASE_ALREADY_CONCLUDED' || key === 'CASE_HELD_BY_OTHER' || key === 'CONFLICT'
    if (inDialog && !stale && key !== 'BAN_REQUIRED') {
      setDialogError(key)
      return
    }
    setRequest(null)
    setDialogError(null)
    const marked = key === 'BAN_REQUIRED' && banRequestMarked(error)
    setNotice({
      tone: 'danger',
      text: t(`administration.errors.${key}`) + (marked ? ` ${t('administration.errors.banRequestMarked')}` : ''),
    })
    void refresh()
  }

  function onClaim() {
    setNotice(null)
    claim.mutate(undefined, {
      onSuccess: () => setNotice({ tone: 'success', text: t('administration.case.claimed') }),
      onError: (error) => failed(error, false),
    })
  }

  function onConfirm(draft: DecisionDraft) {
    setDialogError(null)
    const done = (text: string) => {
      setRequest(null)
      setNotice({ tone: 'success', text })
    }
    if (draft.mode === 'WARN' && draft.userId !== null) {
      const target = view?.allowedActions.warnSubjects.find((s) => s.userId === draft.userId)
      warn.mutate({ userId: draft.userId, reason: draft.reason }, {
        onSuccess: (r) => done(t('administration.case.applied.warn', {
          name: target?.displayName ?? '', level: tEnum('WarningLevel', r.level), count: r.warningCount,
        })),
        onError: (error) => failed(error, true),
      })
    } else if (draft.mode === 'BAN' && draft.choice) {
      ban.mutate({ kind: draft.choice as 'ESCALATING' | 'PERMANENT', reason: draft.reason }, {
        onSuccess: (r) => done(r.endsAt
          ? t('administration.case.applied.banUntil', { time: formatDateTime(r.endsAt) })
          : t('administration.case.applied.banPermanent')),
        onError: (error) => failed(error, true),
      })
    } else if (draft.mode === 'CONCLUDE' && draft.choice) {
      conclude.mutate({ conclusion: draft.choice as 'ACTION_TAKEN' | 'DISMISSED', reason: draft.reason }, {
        onSuccess: () => done(t('administration.case.applied.conclude')),
        onError: (error) => failed(error, true),
      })
    }
  }

  const isOpen = view.status === 'OPEN'
  const subjectId = view.allowedActions.warnSubjects.find((w) => w.role === 'SUBJECT')?.userId ?? null
  function open(mode: DialogMode, userId: number | null) {
    setNotice(null)
    setDialogError(null)
    setRequest({ mode, userId })
  }
  return (
    <PageLayout
      variant="admin3"
      aside={
        <CaseActionPanel
          view={view}
          disabled={submitting}
          claiming={claim.isPending}
          onClaim={onClaim}
          onHoldExpired={() => { void refresh() }}
          onOpen={(next) => open(next, next === 'WARN' ? subjectId : null)}
        />
      }
    >
      <PageHeader
        title={t('administration.case.title', { id: view.id })}
        subtitle={t('administration.case.subtitle', { type: tEnum('ReportTargetType', view.targetType) })}
        actions={
          <StatusLabel tone={isOpen ? 'info' : 'success'} icon={isOpen ? 'schedule' : 'check_circle'}>
            {isOpen ? t('administration.case.status.OPEN') : t('administration.case.status.RESOLVED')}
          </StatusLabel>
        }
      />
      <div aria-live="polite">
        {notice ? <InlineAlert tone={notice.tone} title={notice.text} /> : null}
      </div>
      {view.banRequested && isOpen && !view.subject.hasActiveBan ? (
        <InlineAlert tone="warning" title={t('administration.case.banRequest.title')}>
          {t('administration.case.banRequest.text')}
        </InlineAlert>
      ) : null}
      {view.conclusion ? (
        <InlineAlert tone="success" title={t('administration.case.concluded', { conclusion: tEnum('ReportConclusion', view.conclusion.conclusion) })}>
          {view.conclusion.reason}
        </InlineAlert>
      ) : null}
      <SectionCard title={t('administration.case.summary.title')}>
        <DescriptionList
          items={[
            { term: t('administration.case.summary.priority'), detail: view.priority },
            { term: t('administration.case.summary.openedAt'), detail: formatDateTime(view.openedAt) },
            { term: t('administration.case.summary.reports'), detail: view.reports.length },
          ]}
        />
      </SectionCard>
      <CaseTargetPreview caseId={view.id} target={view.target} subject={view.subject} />
      <CaseReportsTable
        reports={view.reports}
        warnableReporterIds={view.allowedActions.warnSubjects.filter((w) => w.role === 'REPORTER').map((w) => w.userId)}
        onWarnReporter={(userId) => open('WARN', userId)}
      />
      <CaseActionLog actions={view.actions} />
      <CaseHistoryTable history={view.history} />
      {/* Đang giữ vụ thì mọi đường rời màn hình (liên kết, Quay lại, đóng tab, tải lại) đều hỏi lại. */}
      <LeaveGuard active={isOpen && view.hold.heldByMe} confirm={({ proceed, stay }) => <DiscardConfirm kind="leave" onStay={stay} onDiscard={proceed} />} />
      {request ? (
        <CaseDecisionDialog
          key={`${request.mode}-${request.userId ?? ''}`}
          mode={request.mode}
          userId={request.userId}
          view={view}
          submitting={submitting}
          error={dialogError}
          onConfirm={onConfirm}
          onCancel={() => { setRequest(null); setDialogError(null) }}
        />
      ) : null}
    </PageLayout>
  )
}
