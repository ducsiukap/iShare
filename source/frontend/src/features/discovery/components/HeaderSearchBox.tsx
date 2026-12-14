import { useState, useSyncExternalStore } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Button, ComboboxList, SearchField, useComboboxKeys, type ComboOption } from '@/shared/ui'
import { searchHistory } from '../searchHistory'
import { useSearchSuggest } from '../hooks/useSearchSuggest'

export function HeaderSearchBox() {
 const [params] = useSearchParams()
 return <SearchBox key={params.get('q') ?? ''} initial={params.get('q') ?? ''} />
}
function SearchBox({ initial }: { initial: string }) {
 const { t } = useTranslation(); const navigate = useNavigate()
 const [query, setQuery] = useState(initial); const [open, setOpen] = useState(false); const [composing, setComposing] = useState(false)
 const history = useSyncExternalStore(searchHistory.subscribe, searchHistory.getSnapshot)
 const suggestions = useSearchSuggest(open ? query : '', composing)
 const routes = new Map<string, string>()
 const options: ComboOption[] = []
 if (!query.trim()) history.forEach((text, index) => options.push({ id: 'history:' + index, label: text }))
 else if (suggestions.data) {
  const data = suggestions.data
  data.users.slice(0, 3).forEach((user, index) => { const id = 'user:' + user.userId; routes.set(id, '/u/' + encodeURIComponent(user.username)); options.push({ id, label: user.displayName, sub: '@' + user.username, group: index === 0 ? t('discovery.search.users') : undefined }) })
  for (const kind of ['tags', 'topics', 'groups'] as const) data[kind].slice(0, 3).forEach((item, index) => {
   const id = kind + ':' + item.id; routes.set(id, kind === 'tags' ? '/search?tag=' + encodeURIComponent(item.name) : kind === 'topics' ? '/search?topic=' + item.id : '/g/' + item.id)
   options.push({ id, label: kind === 'tags' ? '#' + item.name : item.name, group: index === 0 ? t('discovery.search.' + kind) : undefined })
  })
 }
 const submit = (value: string) => { if (!value.trim() || composing) return; searchHistory.remember(value); setOpen(false); navigate('/search?q=' + encodeURIComponent(value)) }
 const select = (option: ComboOption) => { const route = routes.get(option.id); if (route) { setOpen(false); navigate(route) } else submit(String(option.label)) }
 const keys = useComboboxKeys(options, { onSelect: select, onEnterText: () => submit(query), onClose: () => setOpen(false) })
 return <SearchField defaultValue={initial} preserveWhitespace onSubmit={submit} onQueryChange={value => { setQuery(value); setOpen(true); keys.setActiveIndex(-1) }}
  onInputFocus={() => setOpen(true)} onInputBlur={() => setOpen(false)} onCompositionStart={() => setComposing(true)} onCompositionEnd={() => setComposing(false)}
  onInputKeyDown={event => { if (composing || event.nativeEvent.isComposing) { if (event.key === 'Enter') event.preventDefault(); return } keys.onKeyDown(event) }}
  suggestionsOpen={open} suggestionsId={keys.listId} activeDescendant={keys.activeDescendant}
  suggestions={<ComboboxList id={keys.listId} label={t('discovery.search.suggestions')} options={options} activeIndex={keys.activeIndex} onSelect={select} onHover={keys.setActiveIndex}
   emptyText={suggestions.isError ? t('discovery.search.suggestError') : t('discovery.search.noSuggestions')}
   head={!query.trim() ? <><span>{t('discovery.search.recent')}</span><Button variant="ghost" size="sm" onMouseDown={event => event.preventDefault()} onClick={() => searchHistory.clearBrowserHistory()}>{t('discovery.search.clearHistory')}</Button></> : undefined} />} />
}
