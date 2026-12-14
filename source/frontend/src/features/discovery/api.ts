import { useInfiniteQuery } from '@tanstack/react-query'
import { apiFetch } from '@/shared/api'
export type TrendingKind = 'post' | 'topic' | 'tag'
export interface TrendingPost {
  id: number; title: string; excerpt: string; publishedAt: string; gradeLevel: string | null
  author: { displayName: string; username: string; avatarUrl: string | null; isBanned: boolean } | null
  group: { id: number; name: string } | null
  topics: Array<{ id: number; name: string }>; tags: string[]; upvoteCount: number; commentCount: number
}
export interface TrendingTaxonomy { id: number; name: string; rank: number; score: number; newPostCount: number }
interface Page { items: Array<TrendingPost | TrendingTaxonomy>; nextCursor: string | null }
export const trendingKey = (kind: TrendingKind, epoch: unknown) => ['discovery', 'trending', epoch, kind] as const
export function useTrending(kind: TrendingKind, epoch: unknown) {
  return useInfiniteQuery({
    queryKey: trendingKey(kind, epoch),
    queryFn: ({ pageParam, signal }) => apiFetch<Page>(`/trending/${kind === 'post' ? 'posts' : kind === 'topic' ? 'topics' : 'tags'}`, {
      auth: 'none', signal, query: { cursor: pageParam }, handles: (error) => [409, 503].includes(error.status),
    }),
    initialPageParam: null as string | null, getNextPageParam: (page) => page.nextCursor,
    staleTime: Infinity, refetchOnWindowFocus: false, retry: false,
  })
}
