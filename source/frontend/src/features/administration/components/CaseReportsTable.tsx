import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { formatDateTime, formatNumber } from '@/shared/format'
import { tEnum } from '@/shared/i18n'
import { Button, DataTable, Dialog, IconButton, Menu, SectionCard, type Column, type MenuEntry } from '@/shared/ui'
import { useSession } from '@/shared/auth'
import { canOpenRecord, formatConcentration } from '../model'
import { Person } from './Person'
import type { ReportView } from '../types'

/** Bảng các báo cáo của vụ — chỉ Mod, Admin thấy (BR-M08-14). */
export interface CaseReportsTableProps {
  reports: ReportView[]
  /** Người báo cáo mà người giữ vụ được phép cảnh cáo (báo cáo ác ý). Rỗng khi không giữ vụ. */
  warnableReporterIds?: number[]
  onWarnReporter?: (userId: number) => void
}

export function CaseReportsTable({ reports, warnableReporterIds = [], onWarnReporter }: CaseReportsTableProps) {
  const { t } = useTranslation()
  const { user } = useSession()
  const [viewing, setViewing] = useState<{ urls: string[]; index: number } | null>(null)
  const columns: Column<ReportView>[] = [
    {
      key: 'reporter',
      header: t('administration.case.reports.reporter'),
      render: (r) =>
        r.isAiCreated || !r.reporter ? (
          t('administration.case.reports.ai')
        ) : (
          <Person person={{ userId: r.reporter.userId, username: r.reporter.username, displayName: r.reporter.displayName, avatarUrl: r.reporter.avatarUrl, status: r.reporter.status, role: r.reporter.role }} />
        ),
    },
    { key: 'reason', header: t('administration.case.reports.reason'), render: (r) => tEnum('ReportReason', r.reason) },
    { key: 'description', header: t('administration.case.reports.description'), render: (r) => r.description ?? '—' },
    {
      key: 'concentration',
      header: t('administration.case.reports.concentration'),
      numeric: true,
      render: (r) => (r.isAiCreated ? '—' : (formatConcentration(r.concentrationIndex) ?? t('administration.case.reports.noData'))),
    },
    {
      key: 'evidence',
      header: t('administration.case.reports.evidence'),
      render: (r) =>
        r.evidenceUrls.length === 0 ? (
          '—'
        ) : (
          <span className="is-row">
            {r.evidenceUrls.map((url, i) => (
              <button
                key={url}
                type="button"
                className="app-evidence"
                aria-label={t('administration.case.reports.openEvidence', { n: i + 1, total: r.evidenceUrls.length })}
                onClick={() => setViewing({ urls: r.evidenceUrls, index: i })}
              >
                <img src={url} alt="" loading="lazy" />
              </button>
            ))}
          </span>
        ),
    },
    { key: 'at', header: t('administration.case.reports.at'), render: (r) => formatDateTime(r.reportedAt) },
  ]
  const person = (r: ReportView) =>
    r.reporter ? { userId: r.reporter.userId, username: r.reporter.username, displayName: r.reporter.displayName, avatarUrl: r.reporter.avatarUrl, status: r.reporter.status, role: r.reporter.role } : null
  const hasMenu = (r: ReportView) => !r.isAiCreated && !!r.reporter && (canOpenRecord(user, person(r)) || warnableReporterIds.includes(r.reporter.userId))
  if (reports.some(hasMenu)) {
    // Mọi việc với người báo cáo nằm trong menu "…" ở dòng của họ. Người báo cáo chỉ bị cảnh cáo thông thường, không bị ban
    // (BR-M08-18, giả định A2 của thiết kế), nên chỉ có xem trang cá nhân và cảnh cáo.
    columns.push({
      key: 'actions',
      header: t('administration.case.reports.actions'),
      render: (r) => {
        if (!hasMenu(r) || !r.reporter) return null
        const name = r.reporter.displayName
        const items: MenuEntry[] = []
        const ref = person(r)
        if (canOpenRecord(user, ref)) items.push({ type: 'link', label: t('administration.case.reports.viewRecord'), icon: 'person', href: `/mod/users/${ref.userId}` })
        if (onWarnReporter && warnableReporterIds.includes(r.reporter.userId)) {
          const userId = r.reporter.userId
          items.push({ type: 'separator' }, { type: 'item', label: t('administration.case.reports.warnReporter'), icon: 'warning', onSelect: () => onWarnReporter(userId) })
        }
        return (
          <Menu
            trigger={<IconButton icon="more_horiz" size="sm" label={t('administration.case.reports.rowMenu', { name })} />}
            label={t('administration.case.reports.rowMenu', { name })}
            items={items}
          />
        )
      },
    })
  }

  return (
    <SectionCard title={t('administration.case.reports.title', { count: formatNumber(reports.length) })}>
      <DataTable caption={t('administration.case.reports.caption')} columns={columns} rows={reports} rowKey={(r) => r.id} />
      {viewing ? (
        <Dialog
          open
          onClose={() => setViewing(null)}
          title={t('administration.case.reports.evidenceTitle', { n: viewing.index + 1, total: viewing.urls.length })}
          closeLabel={t('ui.close')}
          footer={
            viewing.urls.length > 1 ? (
              <>
                <Button disabled={viewing.index === 0} onClick={() => setViewing({ ...viewing, index: viewing.index - 1 })}>
                  {t('administration.case.reports.prev')}
                </Button>
                <Button disabled={viewing.index === viewing.urls.length - 1} onClick={() => setViewing({ ...viewing, index: viewing.index + 1 })}>
                  {t('administration.case.reports.next')}
                </Button>
              </>
            ) : undefined
          }
        >
          <img className="app-evidence-large" src={viewing.urls[viewing.index]} alt={t('administration.case.reports.evidenceAlt', { n: viewing.index + 1 })} />
        </Dialog>
      ) : null}
    </SectionCard>
  )
}
