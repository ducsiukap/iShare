import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, useLocation } from 'react-router'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { HeaderSearchBox } from './HeaderSearchBox'
import { searchHistory } from '../searchHistory'
const f = vi.hoisted(() => ({ fetch: vi.fn() }))
vi.mock('@/shared/api', async original => ({ ...await original<object>(), apiFetch: f.fetch }))
vi.mock('@/shared/auth', () => ({ useSession: () => ({ epoch: 'guest', status: 'guest', user: null }) }))
afterEach(cleanup)
beforeEach(() => { f.fetch.mockReset(); searchHistory.clearBrowserHistory() })
function Location() { const location = useLocation(); return <output>{location.pathname + location.search}</output> }
function show() { const client = new QueryClient({ defaultOptions: { queries: { retry: false } } }); render(<QueryClientProvider client={client}><MemoryRouter><HeaderSearchBox /><Location /></MemoryRouter></QueryClientProvider>); return screen.getByRole('combobox') }
const data = { users: [{ userId: 1, username: 'lan', displayName: 'Lan', avatarUrl: null }], tags: [{ id: 2, name: 'toan' }], topics: [{ id: 3, name: 'Toán học' }], groups: [{ id: 4, name: 'Nhóm Toán' }] }
it('Enter records original query before navigation without waiting for suggest', () => { const input = show(); fireEvent.change(input, { target: { value: ' Toán ' } }); fireEvent.keyDown(input, { key: 'Enter' }); expect(searchHistory.getSnapshot()).toEqual([' Toán ']); expect(screen.getByRole('status').textContent).toBe('/search?q=%20To%C3%A1n%20'); expect(f.fetch).not.toHaveBeenCalled() })
it('history supports keyboard selection and immediate clear', () => { searchHistory.remember('Lịch sử'); const input = show(); fireEvent.focus(input); fireEvent.keyDown(input, { key: 'ArrowDown' }); fireEvent.keyDown(input, { key: 'Enter' }); expect(screen.getByRole('status').textContent).toContain('/search?q='); fireEvent.change(screen.getByRole('combobox'), { target: { value: '' } }); fireEvent.focus(screen.getByRole('combobox')); fireEvent.click(screen.getByRole('button', { name: 'Xóa toàn bộ' })); expect(searchHistory.getSnapshot()).toEqual([]) })
it('debounces 300ms, suppresses IME and renders all four groups; entity routes do not remember', async () => { f.fetch.mockResolvedValue(data); const input = show(); fireEvent.focus(input); fireEvent.compositionStart(input); fireEvent.change(input, { target: { value: 'toan' } }); await new Promise(resolve => setTimeout(resolve, 320)); expect(f.fetch).not.toHaveBeenCalled(); fireEvent.compositionEnd(input); expect(f.fetch).not.toHaveBeenCalled(); expect(await screen.findByRole('option', { name: /Lan/ })).toBeTruthy(); expect(screen.getAllByRole('option')).toHaveLength(4); fireEvent.click(screen.getByRole('option', { name: 'Toán học' })); expect(screen.getByRole('status').textContent).toBe('/search?topic=3'); expect(searchHistory.getSnapshot()).toEqual([]) })
it('suggest failure still permits Enter search', async () => { f.fetch.mockRejectedValue({ status: 429 }); const input = show(); fireEvent.focus(input); fireEvent.change(input, { target: { value: 'test' } }); await waitFor(() => expect(screen.getByText('Chưa tải được gợi ý. Nhấn Enter để tìm kiếm.')).toBeTruthy()); fireEvent.keyDown(input, { key: 'Enter' }); expect(searchHistory.getSnapshot()).toEqual(['test']) })
