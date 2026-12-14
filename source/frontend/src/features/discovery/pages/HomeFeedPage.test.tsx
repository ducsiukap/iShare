import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, useLocation } from 'react-router'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import HomeFeedPage from './HomeFeedPage'
const f = vi.hoisted(() => ({ fetch: vi.fn() }))
vi.mock('@/shared/api', async (original) => ({ ...await original<object>(), apiFetch: f.fetch }))
vi.mock('@/shared/auth', () => ({ useSession: () => ({ epoch: 'guest', status: 'guest', user: null }) }))
afterEach(cleanup)
beforeEach(() => { f.fetch.mockReset() })
function show(path = '/') {
 const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
 render(<QueryClientProvider client={client}><MemoryRouter initialEntries={[path]}><HomeFeedPage /><LocationProbe /></MemoryRouter></QueryClientProvider>)
}
function LocationProbe() { return <output data-testid="location">{useLocation().search}</output> }
const post = { id: 1, title: 'Bài thịnh hành', excerpt: 'Nội dung', author: null, publishedAt: '2026-12-14T00:00:00Z', gradeLevel: null, group: { id: 4, name: 'Nhóm Toán' }, topics: [], tags: [], upvoteCount: 3, commentCount: 2 }
it('requires login for Following and Group without querying private feed', async () => {
 show('/?tab=following')
 expect(screen.getByRole('heading', { name: 'Đăng nhập để xem bảng tin' })).toBeTruthy()
 expect(f.fetch).not.toHaveBeenCalled()
 fireEvent.click(screen.getByRole('tab', {name:'Nhóm'}))
 expect(screen.getByRole('heading', { name: 'Đăng nhập để xem bảng tin' })).toBeTruthy()
 expect(f.fetch).not.toHaveBeenCalled()
})
it('loads Guest Newest and follows its tail cursor', async () => {
 f.fetch.mockResolvedValueOnce({items:[post],head:'head',nextCursor:'tail',prependCursor:null,hasMore:true,scopeFingerprint:'scope',emptyReason:null})
  .mockResolvedValueOnce({items:[{...post,id:9,title:'Bài tiếp theo'}],head:'head',nextCursor:null,prependCursor:null,hasMore:false,scopeFingerprint:'scope',emptyReason:null})
 show('/?tab=newest')
 expect(await screen.findByRole('heading',{name:post.title})).toBeTruthy()
 expect(f.fetch.mock.calls[0][0]).toBe('/feed')
 expect(f.fetch.mock.calls[0][1].query.tab).toBe('newest')
 fireEvent.click(screen.getByRole('button',{name:'Tải thêm'}))
 expect(await screen.findByRole('heading',{name:'Bài tiếp theo'})).toBeTruthy()
 expect(f.fetch.mock.calls[1][1].query.cursor).toBe('tail')
})
it('loads real Trending contract, anonymous card, and appends next pinned page', async () => {
 f.fetch.mockResolvedValueOnce({ items: [post], nextCursor: 'pinned' }).mockResolvedValueOnce({ items: [{ ...post, id: 2, title: 'Bài thứ hai' }], nextCursor: null })
 show()
 expect(await screen.findByRole('heading', { name: post.title })).toBeTruthy()
 expect(screen.getByText('Ẩn danh')).toBeTruthy()
 expect(screen.getByRole('link', { name: post.title }).getAttribute('href')).toBe('/p/1')
 expect(screen.getByRole('link', { name: 'Nhóm Toán' }).getAttribute('href')).toBe('/g/4')
 fireEvent.click(screen.getByRole('button', { name: 'Tải thêm' }))
 expect(await screen.findByRole('heading', { name: 'Bài thứ hai' })).toBeTruthy()
 expect(f.fetch.mock.calls[1][1].query.cursor).toBe('pinned')
 expect(screen.queryByText('Có bài mới')).toBeNull()
})
it('shows taxonomy ranks and formats tag exactly once', async () => {
 f.fetch.mockResolvedValue({ items: [{ id: 7, name: 'toanhoc', rank: 21, score: 8, newPostCount: 2 }], nextCursor: null })
 show('/?sub=tag')
 expect(await screen.findByRole('link', { name: '#toanhoc' })).toBeTruthy()
 expect(screen.getByText('21')).toBeTruthy()
 expect(f.fetch.mock.calls[0][0]).toBe('/trending/tags')
})
it('switches subtab using a separate snapshot query', async () => {
 f.fetch.mockImplementation((path: string) => Promise.resolve({ items: path.endsWith('topics') ? [{ id: 7, name: 'Toán học', rank: 1, score: 8, newPostCount: 2 }] : [], nextCursor: null }))
 show()
 await waitFor(() => expect(f.fetch.mock.calls.length).toBe(1))
 fireEvent.click(screen.getByRole('tab', { name: 'Chủ đề' }))
 expect(await screen.findByRole('link', { name: 'Toán học' })).toBeTruthy()
})
it('removes the Trending subtab when switching to a regular feed', () => {
 f.fetch.mockResolvedValue({ items: [], nextCursor: null })
 show('/?sub=tag')
 fireEvent.click(screen.getByRole('tab', { name: 'Đang theo dõi' }))
 expect(screen.getByTestId('location').textContent).toBe('?tab=following')
})
it('renders empty and recoverable error states', async () => {
 f.fetch.mockRejectedValueOnce(new Error('offline')).mockResolvedValueOnce({ items: [], nextCursor: null })
 show()
 expect(await screen.findByRole('heading', { name: 'Chưa tải được bảng tin' })).toBeTruthy()
 fireEvent.click(screen.getByRole('button', { name: 'Thử lại' }))
 expect(await screen.findByRole('heading', { name: 'Chưa có bài thịnh hành' })).toBeTruthy()
})
