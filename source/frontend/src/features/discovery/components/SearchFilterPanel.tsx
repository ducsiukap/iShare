import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Button, Combobox, SectionCard, Select, Switch, TextField } from '@/shared/ui'
import { useSearchSuggest } from '../hooks/useSearchSuggest'
import type { TopicHeader } from '../hooks/useSearchPosts'
export function SearchFilterPanel({ params, authenticated, activeTopic, update, prompt }: { params: URLSearchParams; authenticated: boolean; activeTopic?: TopicHeader | null; update: (key: string, value: string) => void; prompt: () => void }) {
 const { t } = useTranslation(); const [topicQuery, setTopicQuery] = useState(''); const suggestions = useSearchSuggest(topicQuery)
 const topicOptions = suggestions.data?.topics.map(topic => ({ id: String(topic.id), label: topic.name })) ?? []
 const keyword = !!params.get('q')?.trim()
 return <SectionCard title={t('discovery.search.filters')}><div className="is-col">
  <Combobox label={t('discovery.search.topics')} value={topicQuery || activeTopic?.name || ''} onInputChange={value => { setTopicQuery(value); if (!value) update('topic', '') }} options={topicOptions}
   onSelect={option => { setTopicQuery(String(option.label)); update('topic', option.id) }} emptyText={t('discovery.search.noSuggestions')} />
  <TextField label={t('discovery.search.tags')} value={params.get('tag') ?? ''} onChange={event => update('tag', event.target.value)} />
  <Select label={t('discovery.search.time')} value={params.get('time') ?? 'ALL'} onChange={event => update('time', event.target.value)} options={['ALL', 'TODAY', 'THIS_WEEK', 'THIS_MONTH'].map(value => ({ value, label: t('discovery.search.time_' + value) }))} />
  <Select label={t('discovery.search.sort')} value={keyword ? params.get('sort') ?? 'RELEVANCE' : params.get('sort') === 'TOP' ? 'TOP' : 'NEWEST'} onChange={event => update('sort', event.target.value)} options={(keyword ? ['RELEVANCE', 'NEWEST', 'TOP'] : ['NEWEST', 'TOP']).map(value => ({ value, label: t('discovery.search.sort_' + value) }))} />
  <Switch label={t('discovery.search.following')} checked={authenticated && params.get('following') === 'true'} onCheckedChange={checked => authenticated ? update('following', checked ? 'true' : '') : prompt()} />
  <Switch label={t('discovery.search.smart')} checked={false} onCheckedChange={prompt} />
  <Button variant="ghost" onClick={() => { setTopicQuery(''); update('*', '') }}>{t('discovery.search.clearFilters')}</Button>
 </div></SectionCard>
}
