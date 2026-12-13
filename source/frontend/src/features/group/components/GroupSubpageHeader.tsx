import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { Anchor, InlineAlert, SectionCard, StatusLabel, Tabs, buttonClass, type TabItem } from '@/shared/ui'
import type { GroupView } from '../types'

export type GroupSubpageTab = 'posts' | 'members' | 'requests' | 'queue' | 'blocked'

export interface GroupSubpageHeaderProps {
  group: GroupView
  activeTab: GroupSubpageTab
}

export function GroupSubpageHeader({ group, activeTab }: GroupSubpageHeaderProps) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const locked = group.modState === 'LOCKED'
  const can = (action: GroupView['allowedActions'][number]) =>
    group.allowedActions.includes(action)

  const tabs: TabItem[] = [
    { id: 'posts', label: t('group.view.tabPosts') },
    { id: 'members', label: t('group.view.tabMembers') },
  ]
  if (can('MANAGE_REQUESTS')) {
    tabs.push({ id: 'requests', label: t('group.view.tabRequests') })
  }
  if (can('MANAGE_QUEUE')) {
    tabs.push({ id: 'queue', label: t('group.view.tabQueue') })
  }
  if (can('MANAGE_BLOCKS')) {
    tabs.push({ id: 'blocked', label: t('group.view.tabBlocks') })
  }

  return (
    <>
      <SectionCard>
        <div className="is-pagehead app-items-start">
          <div className="is-col app-gap-2">
            <div className="is-row app-gap-2">
              <StatusLabel icon={group.privacy === 'PUBLIC' ? 'group' : 'lock'}>
                {group.privacy === 'PUBLIC' ? t('ui.group.public') : t('ui.group.private')}
              </StatusLabel>
              {locked ? (
                <StatusLabel icon="lock" tone="danger">
                  {t('ui.group.locked')}
                </StatusLabel>
              ) : null}
            </div>
            <h1 className="is-h1">{group.name}</h1>
            {group.description ? <p className="is-muted">{group.description}</p> : null}
          </div>

          <div className="is-row app-gap-2">
            {can('EDIT_SETTINGS') ? (
              <Anchor className={buttonClass()} href={`/g/${group.id}/settings`}>
                {t('group.view.settings')}
              </Anchor>
            ) : null}
          </div>
        </div>
      </SectionCard>

      {locked ? (
        <InlineAlert tone="warning" title={t('group.view.lockedTitle')}>
          {t('group.view.lockedText')}
        </InlineAlert>
      ) : null}

      <Tabs
        label={t('group.view.tabsAria')}
        tabs={tabs}
        value={activeTab}
        onChange={(nextTab) => {
          if (nextTab === 'posts') navigate(`/g/${group.id}`)
          else if (nextTab === 'members') navigate(`/g/${group.id}/members`)
          else if (nextTab === 'requests') navigate(`/g/${group.id}/requests`)
          else if (nextTab === 'queue') navigate(`/g/${group.id}/queue`)
          else if (nextTab === 'blocked') navigate(`/g/${group.id}/blocked`)
        }}
      />
    </>
  )
}
