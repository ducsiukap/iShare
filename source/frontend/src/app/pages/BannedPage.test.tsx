import { act,cleanup,render,screen } from '@testing-library/react'
import { afterEach,expect,it,vi } from 'vitest'
import { MemoryRouter } from 'react-router'
import BannedPage from './BannedPage'
const f=vi.hoisted(()=>({get:vi.fn(),logout:vi.fn(),session:{epoch:'ban-one'}}))
vi.mock('@/features/administration/api',()=>({getCurrentBan:f.get}))
vi.mock('@/features/user/api',()=>({getMe:vi.fn()}))
vi.mock('@/shared/auth',()=>({useSession:()=>f.session,logout:f.logout}))
afterEach(()=>{cleanup();vi.resetAllMocks()})
it('shows owner current ban data without exposing MyAppeals',async()=>{
 f.get.mockResolvedValue({banId:7,reason:'Current reason',kind:'PERMANENT',startedAt:'2026-12-01T00:00:00Z',endsAt:null,appealDeadline:'2027-03-01T00:00:00Z',appealable:true,appealStatus:'NONE',appealReason:null,serverNow:'2026-12-08T00:00:00Z'})
 await act(async()=>{render(<MemoryRouter><BannedPage/></MemoryRouter>)})
 expect(screen.getByText('Current reason')).toBeTruthy()
 expect(screen.queryByRole('link',{name:/khiếu nại/i})).toBeNull()
})
