import { useInfiniteQuery } from '@tanstack/react-query'
import { apiFetch } from '@/shared/api'
import { useSession } from '@/shared/auth'
import type { TrendingPost } from '../api'
import type { SearchSuggestions } from './useSearchSuggest'
export interface TopicHeader { id: number; name: string; following: boolean }
export interface SearchPageResult { items: TrendingPost[]; secondary: SearchSuggestions | null; nextCursor: string | null; capReached: boolean; loadedCount: number; activeTopic: TopicHeader | null }
export function searchInput(params: URLSearchParams, authenticated: boolean) {
 const q = params.get('q') ?? ''; const topic = params.get('topic') ?? params.get('topicId') ?? ''
 const tag = params.get('tag') ?? ''; const time = ['TODAY', 'THIS_WEEK', 'THIS_MONTH'].includes(params.get('time') ?? '') ? params.get('time')! : 'ALL'
 const following = authenticated && params.get('following') === 'true'
 const sort = ['NEWEST', 'TOP'].includes(params.get('sort') ?? '') ? params.get('sort')! : q.trim() ? 'RELEVANCE' : 'NEWEST'
 return { q, topicId: /^\d+$/.test(topic) ? Number(topic) : undefined, tag, time, following, sort }
}
export function useSearchPosts(params: URLSearchParams) {
 const { epoch, status } = useSession(); const input = searchInput(params, status === 'ready')
 const enabled = !!(input.q.trim() || input.topicId || input.tag.trim() || input.following || input.time !== 'ALL')
 const result = useInfiniteQuery({ queryKey: ['discovery', 'search', epoch, input], enabled,
  queryFn: ({ signal, pageParam }) => apiFetch<SearchPageResult>('/search/posts', { signal, query: { ...input, cursor: pageParam }, handles: error => [400, 409, 429, 503].includes(error.status) }),
  initialPageParam: null as string | null, getNextPageParam: page => page.nextCursor, retry: false, refetchOnWindowFocus: false })
 return { ...result, enabled, input }
}
