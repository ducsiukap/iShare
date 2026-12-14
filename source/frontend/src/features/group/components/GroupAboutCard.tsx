import { useTranslation } from 'react-i18next'
import { DescriptionList, SectionCard } from '@/shared/ui'
import type { GroupView } from '../types'

export function GroupAboutCard({ group }: { group: GroupView }) {
  const { t } = useTranslation()
  return (
    <SectionCard compact title={t('group.view.aboutTitle')}>
      <DescriptionList
        items={[
          { term: t('group.view.preApproval'), detail: t(group.isPreApprovalOn ? 'group.common.on' : 'group.common.off') },
          { term: t('group.view.anonymous'), detail: t(group.isAnonymousOn ? 'group.common.on' : 'group.common.off') },
        ]}
      />
    </SectionCard>
  )
}
