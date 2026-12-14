import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import SearchPage from './SearchPage'
const f = vi.hoisted(() => ({ fetch: vi.fn() }))
vi.mock('@/shared/api', async original => ({ ...await original<object>(), apiFetch: f.fetch }))
vi.mock('@/shared/auth', () => ({ useSession: () => ({ epoch: 'guest', status: 'guest', user: null }) }))
afterEach(cleanup)
beforeEach(() => { f.fetch.mockReset() })
const secondary = { users: [{ userId: 1, username: 'lan', displayName: 'Lan', avatarUrl: null }], tags: [], topics: [], groups: [] }
const page = { items: [], secondary: null, nextCursor: null, capReached: false, loadedCount: 0, activeTopic: null }
it('shows cap only after 120 unique posts and keeps anonymous cards safe', async () => {
 const post = { title: 'Bài viết', excerpt: '', publishedAt: '2026-12-14T00:00:00Z', gradeLevel: null, author: null, group: null, topics: [], tags: [], upvoteCount: 0, commentCount: 0 }
 f.fetch.mockResolvedValue({ ...page, items: Array.from({ length: 120 }, (_, index) => ({ ...post, id: index + 1 })), capReached: true, loadedCount: 120 })
 show('/search?q=toan'); expect(await screen.findByText('Bạn đã xem 120 kết quả phù hợp nhất')).toBeTruthy(); expect(screen.getAllByText('Ẩn danh')).toHaveLength(120)
})
function show(path = '/search') { const client = new QueryClient({ defaultOptions: { queries: { retry: false } } }); render(<QueryClientProvider client={client}><MemoryRouter initialEntries={[path]}><SearchPage /></MemoryRouter></QueryClientProvider>) }
it('idle performs zero HTTP and hides relevance', () => { show(); expect(screen.getByText('Nhập từ khóa để tìm kiếm')).toBeTruthy(); expect(f.fetch).not.toHaveBeenCalled(); expect(screen.queryByRole('option', { name: 'Liên quan nhất' })).toBeNull() })
it('keyword renders only first-page secondary and empty state', async () => { f.fetch.mockResolvedValue({ ...page, secondary }); show('/search?q=toan'); expect(await screen.findByRole('link', { name: 'Lan · @lan' })).toBeTruthy(); expect(screen.getByText('Không tìm thấy kết quả')).toBeTruthy(); expect(f.fetch.mock.calls[0][1].query.q).toBe('toan') })
it('browse maps topic alias and renders header without relevance', async () => { f.fetch.mockResolvedValue({ ...page, activeTopic: { id: 7, name: 'Toán học', following: false } }); show('/search?topic=7'); expect(await screen.findByRole('heading', { name: 'Toán học' })).toBeTruthy(); expect(f.fetch.mock.calls[0][1].query.topicId).toBe(7); expect(screen.queryByRole('option', { name: 'Liên quan nhất' })).toBeNull() })
it('guest following prompts login and stays off with no private HTTP', async () => { show(); const toggle = screen.getByRole('switch', { name: 'Chỉ người / Chủ đề đang theo dõi' }); fireEvent.click(toggle); expect(await screen.findByRole('dialog')).toBeTruthy(); expect(toggle.getAttribute('aria-checked')).toBe('false'); expect(f.fetch).not.toHaveBeenCalled() })
it('error retry recovers without showing an early cap', async () => { f.fetch.mockRejectedValueOnce(Error('offline')).mockResolvedValueOnce({ ...page, capReached: true, loadedCount: 120 }); show('/search?q=test'); fireEvent.click(await screen.findByRole('button', { name: 'Thử lại' })); await waitFor(() => expect(screen.getByText('Không tìm thấy kết quả')).toBeTruthy()); expect(screen.queryByText('Bạn đã xem 120 kết quả phù hợp nhất')).toBeNull() })
