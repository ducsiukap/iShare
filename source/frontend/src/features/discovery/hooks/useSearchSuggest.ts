import { useEffect, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { apiFetch } from '@/shared/api'
import { useSession } from '@/shared/auth'
export interface NamedSuggestion { id: number; name: string }
export interface UserSuggestion { userId: number; username: string; displayName: string; avatarUrl: string | null }
export interface SearchSuggestions { users: UserSuggestion[]; tags: NamedSuggestion[]; topics: NamedSuggestion[]; groups: NamedSuggestion[] }
export function useSearchSuggest(query: string, composing = false) {
 const { epoch } = useSession()
 const [debounced, setDebounced] = useState('')
 useEffect(() => { setDebounced(''); if (composing || !query.trim()) return; const timer = setTimeout(() => setDebounced(query), 300); return () => clearTimeout(timer) }, [query, composing])
 const result = useQuery({ queryKey: ['discovery', 'suggest', epoch, debounced], enabled: !composing && !!debounced.trim() && debounced === query,
  queryFn: ({ signal }) => apiFetch<SearchSuggestions>('/search/suggest', { signal, query: { q: debounced }, handles: error => [400, 429, 503].includes(error.status) }), retry: false })
 return { ...result, data: !composing && debounced === query ? result.data : undefined }
}
