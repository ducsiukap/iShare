import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import CreateGroupPage from './CreateGroupPage'

const f = vi.hoisted(() => ({
  createGroup: vi.fn(),
  navigate: vi.fn(),
}))

vi.mock('../api', () => ({
  createGroup: f.createGroup,
}))

vi.mock('react-router', async (importOriginal) => {
  const actual = await importOriginal<typeof import('react-router')>()
  return {
    ...actual,
    useNavigate: () => f.navigate,
  }
})

afterEach(() => {
  cleanup()
})

beforeEach(() => {
  f.createGroup.mockReset()
  f.navigate.mockReset()
})

it('validates 100/500 char bounds locally while preserving draft', async () => {
  render(
    <MemoryRouter>
      <CreateGroupPage />
    </MemoryRouter>,
  )

  const nameInput = screen.getByLabelText('Tên nhóm') as HTMLInputElement
  const descInput = screen.getByLabelText(/Mô tả/) as HTMLTextAreaElement

  fireEvent.change(nameInput, { target: { value: '   ' } })
  fireEvent.change(descInput, { target: { value: 'a'.repeat(501) } })
  fireEvent.click(screen.getByRole('button', { name: 'Tạo nhóm' }))

  expect(f.createGroup).not.toHaveBeenCalled()
  expect(screen.getByText('Tên nhóm không được trống')).toBeTruthy()
  expect(screen.getByText('Mô tả nhóm tối đa 500 ký tự')).toBeTruthy()
  expect(descInput.value).toHaveLength(501)
})

it('preserves draft on 429 quota error and 503 busy error, and navigates to /g/:id on 201', async () => {
  f.createGroup.mockRejectedValueOnce(new ApiError(429, 'Bạn đã tạo tối đa 5 nhóm trong 24 giờ', null))

  render(
    <MemoryRouter>
      <CreateGroupPage />
    </MemoryRouter>,
  )

  const nameInput = screen.getByLabelText('Tên nhóm') as HTMLInputElement
  fireEvent.change(nameInput, { target: { value: 'CLB Sinh học 11' } })
  fireEvent.click(screen.getByRole('button', { name: 'Tạo nhóm' }))

  expect(await screen.findByText('Bạn đã tạo tối đa 5 nhóm trong 24 giờ')).toBeTruthy()
  expect(nameInput.value).toBe('CLB Sinh học 11')

  f.createGroup.mockRejectedValueOnce(new ApiError(503, 'Tính năng nhóm đang tạm tắt', null))
  fireEvent.click(screen.getByRole('button', { name: 'Tạo nhóm' }))
  expect(await screen.findByText('Tính năng nhóm đang tạm tắt')).toBeTruthy()

  f.createGroup.mockResolvedValueOnce({
    id: 14,
    name: 'CLB Sinh học 11',
    description: null,
    privacy: 'PUBLIC',
    role: 'OWNER',
    joinedAt: '2026-11-01T00:00:00Z',
    inviteLink: 'https://ishare.vn/g/14?invite=abc',
  })
  fireEvent.click(screen.getByRole('button', { name: 'Tạo nhóm' }))

  await waitFor(() => expect(f.navigate).toHaveBeenCalledWith('/g/14'))
})
