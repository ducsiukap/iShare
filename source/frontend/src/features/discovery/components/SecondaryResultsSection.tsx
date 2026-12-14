import { useTranslation } from 'react-i18next'
import { Link, SectionCard } from '@/shared/ui'
import type { SearchSuggestions } from '../hooks/useSearchSuggest'
export function SecondaryResultsSection({ data }: { data: SearchSuggestions }) {
 const { t } = useTranslation()
 return <section aria-label={t('discovery.search.related')} className="is-col">
  {data.users.length ? <SectionCard title={t('discovery.search.users')}><ul className="is-list">{data.users.map(user => <li key={user.userId}><Link href={'/u/' + encodeURIComponent(user.username)}>{user.displayName} · @{user.username}</Link></li>)}</ul></SectionCard> : null}
  {(['tags', 'topics', 'groups'] as const).map(kind => data[kind].length ? <SectionCard key={kind} title={t('discovery.search.' + kind)}><div className="is-chips">{data[kind].map(item => <Link key={item.id} href={kind === 'groups' ? '/g/' + item.id : '/search?' + (kind === 'tags' ? 'tag=' + encodeURIComponent(item.name) : 'topic=' + item.id)}>{kind === 'tags' ? '#' + item.name : item.name}</Link>)}</div></SectionCard> : null)}
 </section>
}
