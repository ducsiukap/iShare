import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { MemoryRouter } from 'react-router'
import PolicyPage from './PolicyPage'
import { policyReturnPath } from '../policyNavigation'

const f = vi.hoisted(() => ({ read: vi.fn(), accept: vi.fn() }))
vi.mock('../api', () => ({ getCurrentPolicy: f.read, acceptCurrentPolicy: f.accept }))
beforeEach(() => { f.read.mockResolvedValue({ id: 8, version: 'v8', content: '# Privacy\nFirst paragraph\n## Data\nSecond paragraph', releasedAt: '2026-12-01T00:00:00Z' }) })
afterEach(() => { cleanup(); vi.resetAllMocks() })
it('renders one version, stable TOC links and a safe return without consent on read or scroll', async () => {
  render(<MemoryRouter initialEntries={['/policy?from=https%3A%2F%2Fevil.test']}><PolicyPage /></MemoryRouter>)
  expect(await screen.findByText('v8')).toBeTruthy()
  expect(screen.getByRole('link', { name: 'Quay lại' }).getAttribute('href')).toBe('/')
  const target = screen.getByRole('link', { name: 'Privacy' }).getAttribute('href')!
  expect(document.getElementById(target.slice(1))).toBeTruthy()
  fireEvent.scroll(window)
  expect(f.accept).not.toHaveBeenCalled()
  expect(screen.queryByRole('button', { name: 'Đồng ý và tiếp tục' })).toBeNull()
})
it('rejects external, encoded and credential-bearing return paths', () => {
  for (const input of ['//evil.test', 'https://evil.test', '/%2f%2fevil.test', '/register?password=secret', '/login#token', '/unknown']) expect(policyReturnPath(input)).toBe('/')
  expect(policyReturnPath('/register')).toBe('/register')
})
