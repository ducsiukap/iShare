import { useTranslation } from 'react-i18next'
import { tEnum } from '@/shared/i18n'
import { DescriptionList, SectionCard, StatusLabel } from '@/shared/ui'
import { Person } from './Person'
import type { CaseTargetView, SubjectView } from '../types'

/** Hồ sơ tóm tắt của tài khoản bị báo cáo (vùng đích của SCR-M08-03, biến thể tài khoản). */
export function CaseTargetPreview({ target, subject }: { target: CaseTargetView; subject: SubjectView }) {
  const { t } = useTranslation()
  return (
    <SectionCard title={t('administration.case.target.title')}>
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
