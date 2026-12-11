import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { AvatarEditor } from './AvatarEditor'
const f = vi.hoisted(() => ({ change: vi.fn(), merge: vi.fn(), generation: 1, session: { epoch: 'one', user: { id: 1, avatarUrl: 'old' }, access: { destination: 'APP' } } }))
vi.mock('../api', () => ({ changeAvatar: f.change }))
vi.mock('@/shared/auth', () => ({ useSession: () => f.session }))
vi.mock('@/shared/authCoordinator', () => ({ authCoordinator: { getSession: () => f.session, captureGeneration: () => f.generation, mergeIfEpoch: f.merge } }))
beforeEach(() => { f.session.epoch = 'one'; f.generation = 1; f.change.mockResolvedValue({ avatarUrl: 'https://example.test/new', oldAssetCleanup: 'PENDING' }); f.merge.mockResolvedValue(true); Object.defineProperty(URL, 'createObjectURL', { value: vi.fn(() => 'blob:preview'), configurable: true }); Object.defineProperty(URL, 'revokeObjectURL', { value: vi.fn(), configurable: true }) })
afterEach(() => { cleanup(); vi.resetAllMocks() })
it('uploads one original file without exposing internal cleanup and releases preview URL', async () => {
  const changed = vi.fn(), { container } = render(<AvatarEditor name="Member" src="old" onChanged={changed} />)
  const file = new File(['original'], 'avatar.webp', { type: 'image/webp' })
  await act(async () => { fireEvent.change(container.querySelector('input[type=file]')!, { target: { files: [file] } }) })
  expect(f.change).toHaveBeenCalledExactlyOnceWith(file); expect(changed).toHaveBeenCalledWith('https://example.test/new')
  expect(screen.queryByText(/việc dọn ảnh cũ chưa hoàn tất/)).toBeNull(); expect(URL.revokeObjectURL).toHaveBeenCalledWith('blob:preview'); expect(screen.queryByRole('button', { name: /Gỡ ảnh/ })).toBeNull()
})
it('rejects over decimal 5 MB without uploading', async () => {
  const { container } = render(<AvatarEditor name="Member" />)
  await act(async () => { fireEvent.change(container.querySelector('input[type=file]')!, { target: { files: [new File([new Uint8Array(5_000_001)], 'big.png', { type: 'image/png' })] } }) })
  expect(f.change).not.toHaveBeenCalled(); expect(screen.getByText(/không quá 5 MB/)).toBeTruthy()
})
it('never merges a late result from a superseded session', async () => {
  let resolve!: (value: unknown) => void
  f.change.mockReturnValue(new Promise((r) => { resolve = r })); const { container, unmount } = render(<AvatarEditor name="Member" />)
  fireEvent.change(container.querySelector('input[type=file]')!, { target: { files: [new File(['bytes'], 'avatar.png', { type: 'image/png' })] } }); f.session.epoch = 'two'; f.generation++
  await act(async () => { resolve({ avatarUrl: 'new', oldAssetCleanup: 'DONE' }) }); expect(f.merge).not.toHaveBeenCalled(); unmount(); expect(URL.revokeObjectURL).toHaveBeenCalledWith('blob:preview')
})
