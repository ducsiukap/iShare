import { render, screen, fireEvent, cleanup } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, it, vi } from 'vitest'
import { ProfilePosts } from './ProfilePosts'
const f=vi.hoisted(()=>({ get:vi.fn(), restore:vi.fn() }))
vi.mock('@/shared/api',()=>({apiFetch:f.get}))
vi.mock('@/features/post/api',()=>({restorePost:f.restore}))
vi.mock('@/shared/authCoordinator',()=>({authCoordinator:{captureGeneration:()=>1}}))
afterEach(()=>{cleanup();vi.resetAllMocks()})
it('loads the API page and follows the returned cursor',async()=>{
 f.get.mockResolvedValueOnce({items:[{id:7,title:'Bài viết thật',publishState:'PUBLISHED',createdAt:'2026-12-01T00:00:00Z'}],nextCursor:'next'})
 .mockResolvedValueOnce({items:[{id:6,title:'Trang tiếp theo',publishState:'PUBLISHED',createdAt:'2026-11-01T00:00:00Z'}],nextCursor:null})
 render(<MemoryRouter><ProfilePosts userId={2} tab="posts" /></MemoryRouter>)
 expect((await screen.findByRole('link', { name: 'Bài viết thật' })).getAttribute('href')).toBe('/p/7')
 fireEvent.click(screen.getByText('Xem thêm'))
 expect(await screen.findByText('Trang tiếp theo')).toBeTruthy()
 expect(f.get.mock.calls[1][1].query).toEqual({tab:'posts',cursor:'next'})
})
it('restores a deleted post through the real owner API contract',async()=>{
 f.get.mockResolvedValue({items:[{id:8,title:'Đã xóa',publishState:'DELETED',createdAt:'2026-12-01T00:00:00Z'}],nextCursor:null});f.restore.mockResolvedValue({})
 render(<MemoryRouter><ProfilePosts userId={2} tab="deleted" /></MemoryRouter>)
 fireEvent.click(await screen.findByText('Khôi phục'))
 expect(await screen.findByText('Chưa có bài viết.')).toBeTruthy()
 expect(f.restore).toHaveBeenCalledWith(8)
})
