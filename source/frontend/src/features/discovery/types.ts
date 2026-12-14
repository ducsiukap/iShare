import type { TrendingPost } from './api'
export type FeedTab = 'following' | 'group' | 'newest'
export interface FeedPage { items: TrendingPost[]; head: string | null; nextCursor: string | null; prependCursor: string | null; hasMore: boolean; scopeFingerprint: string; emptyReason: 'NO_RELATION' | 'NO_MATCH' | null }
