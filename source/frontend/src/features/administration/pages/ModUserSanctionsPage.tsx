import { useTranslation } from 'react-i18next'
import { useParams } from 'react-router'
import { ErrorPage } from '@/app/pages/ErrorPage'
import { ApiError } from '@/shared/api'
import { formatDateTime } from '@/shared/format'
import { tEnum } from '@/shared/i18n'
import {
  DataTable, DescriptionList, EmptyState, InlineAlert, Link, PageHeader, PageLayout, SectionCard, Skeleton, StatusLabel,
  type Column,
} from '@/shared/ui'
import { useUserSanctions } from '../api'
import { Person } from '../components/Person'
import type { BanItem, UserSanctionsView, WarningItem } from '../types'

const caseLink = (id: number | null, label: string) =>
  id === null ? '—' : <Link href={`/mod/reports/${id}`} aria-label={label}>#{id}</Link>

/** SCR-M08-07 — /mod/users/:id. Hồ sơ xử phạt của một tài khoản: mức cảnh cáo, các cảnh cáo và các lần ban (tạm thời, chỉ xem). */
export default function ModUserSanctionsPage() {
  const { t } = useTranslation()
  const params = useParams()
  const userId = Number(params.id)
  const valid = Number.isInteger(userId) && userId > 0
  const query = useUserSanctions(valid ? userId : 0)

  if (!valid) return <ErrorPage kind="not-found" />
  if (query.error instanceof ApiError && (query.error.status === 404 || query.error.status === 403)) {
    return <ErrorPage kind={query.error.status === 404 ? 'not-found' : 'forbidden'} />
  }
  const view = query.data
  if (!view) {
    return (
      <PageLayout variant="admin">
        {query.isError ? <InlineAlert tone="danger" title={t('administration.user.loadError')} /> : <><Skeleton /><Skeleton /><Skeleton /></>}
      </PageLayout>
    )
  }
  return <Record view={view} />
}

function Record({ view }: { view: UserSanctionsView }) {
  const { t } = useTranslation()
  const { person, standing, activeBan } = view
  const name = person.displayName || person.username || ''

  const warningColumns: Column<WarningItem>[] = [
    { key: 'at', header: t('administration.user.col.at'), render: (w) => formatDateTime(w.issuedAt) },
    { key: 'level', header: t('administration.user.col.level'), render: (w) => tEnum('WarningLevel', w.levelAfter) },
    { key: 'by', header: t('administration.user.col.by'), render: (w) => (w.issuedByAi ? t('administration.case.reports.ai') : <Person person={w.issuedBy} />) },
    { key: 'reason', header: t('administration.user.col.reason'), render: (w) => w.reason },
    { key: 'case', header: t('administration.user.col.case'), render: (w) => caseLink(w.caseId, t('administration.reports.caseLink', { id: w.caseId })) },
    { key: 'status', header: t('administration.user.col.status'), render: (w) => tEnum('WarningStatus', w.status) },
  ]
  const banColumns: Column<BanItem>[] = [
    { key: 'at', header: t('administration.user.col.at'), render: (b) => formatDateTime(b.startedAt) },
    { key: 'kind', header: t('administration.user.col.kind'), render: (b) => (b.kind === 'PERMANENT' ? t('administration.user.permanent') : t('administration.user.days', { days: b.durationDays })) },
    { key: 'ends', header: t('administration.user.col.ends'), render: (b) => (b.endsAt ? formatDateTime(b.endsAt) : '—') },
    { key: 'by', header: t('administration.user.col.by'), render: (b) => <Person person={b.bannedBy} /> },
    { key: 'reason', header: t('administration.user.col.reason'), render: (b) => b.reason },
    { key: 'case', header: t('administration.user.col.case'), render: (b) => caseLink(b.caseId, t('administration.reports.caseLink', { id: b.caseId })) },
    { key: 'status', header: t('administration.user.col.status'), render: (b) => tEnum('BanStatus', b.status) },
  ]

  return (
    <PageLayout variant="admin">
      <PageHeader
        title={t('administration.user.title')}
        actions={
          person.username && (person.status === 'ACTIVE' || person.status === 'BANNED') ? (
            <Link href={`/u/${person.username}`} target="_blank" rel="noreferrer">{t('administration.user.profile')}</Link>
          ) : undefined
        }
      />
      <SectionCard>
        <Person person={person} size="md" username />
        <DescriptionList
          items={[
            { term: t('administration.case.target.role'), detail: tEnum('UserRole', person.role) },
            { term: t('administration.case.target.status'), detail: tEnum('AccountStatus', person.status) },
            { term: t('administration.case.target.warning'), detail: t('administration.case.target.warningValue', { level: tEnum('WarningLevel', standing.level), count: standing.count }) },
            { term: t('administration.user.probation'), detail: standing.probationEndsAt ? formatDateTime(standing.probationEndsAt) : '—' },
            {
              term: t('administration.case.target.ban'),
              detail: activeBan
                ? <StatusLabel tone="danger" icon="block">{activeBan.endsAt ? t('administration.user.bannedUntil', { time: formatDateTime(activeBan.endsAt) }) : t('administration.user.bannedForever')}</StatusLabel>
                : t('administration.case.target.banNone'),
            },
          ]}
        />
      </SectionCard>
      <SectionCard title={t('administration.user.warnings', { count: view.warnings.length })}>
        <DataTable
          caption={t('administration.user.warningsCaption', { name })}
          columns={warningColumns}
          rows={view.warnings}
          rowKey={(w) => w.id}
          emptyState={<EmptyState icon="history" title={t('administration.user.noWarnings')} />}
        />
      </SectionCard>
      <SectionCard title={t('administration.user.bans', { count: view.bans.length })}>
        <DataTable
          caption={t('administration.user.bansCaption', { name })}
          columns={banColumns}
          rows={view.bans}
          rowKey={(b) => b.id}
          emptyState={<EmptyState icon="history" title={t('administration.user.noBans')} />}
        />
      </SectionCard>
    </PageLayout>
  )
}
