import { useTranslation } from 'react-i18next'
import { tEnum } from '@/shared/i18n'
import { DescriptionList, Link, SectionCard, StatusLabel } from '@/shared/ui'
import { Person } from './Person'
import type { CaseTargetView, SubjectView } from '../types'

export function CaseTargetPreview({ caseId, target, subject }: { caseId: number; target: CaseTargetView; subject: SubjectView }) {
  const { t } = useTranslation()
  const reviewPath = target.kind === 'POST' ? `/p/${target.contentId}/review` : `/c/${target.contentId}`
  return (
    <SectionCard title={t('administration.case.target.title')}>
      {target.contentId != null ? (
        <div className="is-col">
          <Link href={`${reviewPath}?contextType=REPORT_CASE&contextId=${caseId}`}>
            {target.contentTitle || tEnum('ReportTargetType', target.kind)}
          </Link>
          {target.contentText ? <p>{target.contentText}</p> : null}
        </div>
      ) : null}
      <DescriptionList
        items={[
          {
            term: t('administration.case.target.account'),
            detail: (
              <Person
                size="md"
                username
                person={{ userId: target.userId, username: target.username, displayName: target.displayName, avatarUrl: target.avatarUrl, status: target.status, role: target.role }}
              />
            ),
          },
          { term: t('administration.case.target.status'), detail: tEnum('AccountStatus', target.status) },
          { term: t('administration.case.target.role'), detail: tEnum('UserRole', target.role) },
          {
            term: t('administration.case.target.warning'),
            detail: t('administration.case.target.warningValue', { level: tEnum('WarningLevel', subject.warningLevel), count: subject.warningCount }),
          },
          {
            term: t('administration.case.target.ban'),
            detail: subject.hasActiveBan
              ? <StatusLabel tone="danger" icon="block">{t('administration.case.target.banActive')}</StatusLabel>
              : t('administration.case.target.banNone'),
          },
        ]}
      />
    </SectionCard>
  )
}
