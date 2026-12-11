import {act,cleanup,fireEvent,render,screen,waitFor} from '@testing-library/react'
import {afterEach,beforeEach,expect,it,vi} from 'vitest'
import {MemoryRouter,Route,Routes} from 'react-router'
import {ApiError} from '@/shared/api'
import {GoogleAuthControl} from './GoogleAuthControl'
const f=vi.hoisted(()=>({popup:vi.fn(),install:vi.fn(),signup:vi.fn(),read:vi.fn(),cancel:vi.fn(),invalidate:vi.fn()}))
vi.mock('../oauthPopup',()=>({beginGooglePopup:f.popup}))
vi.mock('../api',()=>({installNewSession:f.install,registerGoogle:f.signup,getCurrentPolicy:f.read}))
vi.mock('@/shared/auth',()=>({captureGeneration:()=>7,invalidateGeneration:f.invalidate}))
const auth={access:{destination:'SETUP'}}
beforeEach(()=>{f.popup.mockReturnValue({result:Promise.resolve({outcome:{kind:'SIGNUP_REQUIRED',requestId:'attempt',continuationHandle:'a'.repeat(43)},browserProof:'b'.repeat(43)}),cancel:f.cancel});f.read.mockResolvedValue({id:1,version:'fixture',content:'Test only',releasedAt:'2026-12-01T00:00:00Z'});f.install.mockResolvedValue(true);f.signup.mockResolvedValue(auth)})
afterEach(()=>{cleanup();vi.resetAllMocks()})
function page(){render(<MemoryRouter initialEntries={['/login']}><Routes><Route path='/login' element={<GoogleAuthControl/>}/><Route path='/register/setup' element={<div>setup target</div>}/></Routes></MemoryRouter>)}
it('does not register before explicit unchecked policy consent',async()=>{
 page();await act(async()=>{fireEvent.click(screen.getByRole('button',{name:'Tiếp tục với Google'}))})
 await waitFor(()=>expect((screen.getByRole('checkbox') as HTMLInputElement).disabled).toBe(false));expect(f.signup).not.toHaveBeenCalled();const accept=screen.getByRole('button',{name:'Tạo tài khoản'});expect((accept as HTMLButtonElement).disabled).toBe(true)
 fireEvent.click(screen.getByRole('checkbox'));await act(async()=>{fireEvent.click(accept)})
 expect(f.signup).toHaveBeenCalledWith(expect.objectContaining({continuationHandle:'a'.repeat(43),policyAccepted:true,policyVersionId:1}),'b'.repeat(43));expect(f.install).toHaveBeenCalledWith(auth,7);expect(await screen.findByText('setup target')).toBeTruthy()
})
it('installs an existing account without opening signup or sending registration',async()=>{
 f.popup.mockReturnValue({result:Promise.resolve({outcome:{kind:'AUTHENTICATED',requestId:'attempt',auth},browserProof:'b'.repeat(43)}),cancel:f.cancel});page();await act(async()=>{fireEvent.click(screen.getByRole('button',{name:'Tiếp tục với Google'}))});expect(f.signup).not.toHaveBeenCalled();expect(f.read).not.toHaveBeenCalled();expect(await screen.findByText('setup target')).toBeTruthy()
})
it('cancels a pending popup on departure and invalidates only the captured generation',async()=>{
 f.popup.mockReturnValue({result:new Promise(()=>{}),cancel:f.cancel});const view=render(<MemoryRouter><GoogleAuthControl/></MemoryRouter>);fireEvent.click(screen.getByRole('button',{name:'Tiếp tục với Google'}));view.unmount();expect(f.cancel).toHaveBeenCalled();expect(f.invalidate).toHaveBeenCalledOnce()
})

it('does not install a delayed signup response after cancellation',async()=>{
 let finish!:(auth:unknown)=>void;f.signup.mockReturnValue(new Promise(resolve=>{finish=resolve}));page();await act(async()=>{fireEvent.click(screen.getByRole('button',{name:'Tiếp tục với Google'}))});await waitFor(()=>expect((screen.getByRole('checkbox') as HTMLInputElement).disabled).toBe(false));fireEvent.click(screen.getByRole('checkbox'))
 await act(async()=>{fireEvent.click(screen.getByRole('button',{name:'Tạo tài khoản'}))});fireEvent.click(screen.getByRole('button',{name:'Hủy'}));await act(async()=>{finish(auth)});expect(f.install).not.toHaveBeenCalled();expect(f.invalidate).toHaveBeenCalledOnce()
})

it('requires fresh explicit consent after the server changes the current policy',async()=>{
 f.signup.mockRejectedValueOnce(new ApiError(409,'changed',{currentPolicy:{id:2,version:'next policy',content:'Test only',releasedAt:'2026-12-01T00:00:00Z'}}));page();await act(async()=>{fireEvent.click(screen.getByRole('button',{name:'Tiếp tục với Google'}))});await waitFor(()=>expect((screen.getByRole('checkbox') as HTMLInputElement).disabled).toBe(false));fireEvent.click(screen.getByRole('checkbox'));await act(async()=>{fireEvent.click(screen.getByRole('button',{name:'Tạo tài khoản'}))});expect(await screen.findByText('Chính sách đã thay đổi. Vui lòng đọc và đồng ý phiên bản mới.')).toBeTruthy();expect((screen.getByRole('checkbox') as HTMLInputElement).checked).toBe(false);expect(f.signup).toHaveBeenCalledOnce()
})

it('reports policy load failure and retries only the public policy read',async()=>{
 f.read.mockRejectedValueOnce(new ApiError(503,'unavailable',null));page();await act(async()=>{fireEvent.click(screen.getByRole('button',{name:'Tiếp tục với Google'}))})
 expect(await screen.findByText('Không tải được Chính sách và Điều khoản. Vui lòng tải lại để tiếp tục đăng ký.')).toBeTruthy()
 expect((screen.getByRole('checkbox') as HTMLInputElement).disabled).toBe(true);expect(f.signup).not.toHaveBeenCalled()
 await act(async()=>{fireEvent.click(screen.getByRole('button',{name:'Tải lại chính sách'}))})
 expect(await waitFor(()=>expect((screen.getByRole('checkbox') as HTMLInputElement).disabled).toBe(false))).toBeTruthy();expect((screen.getByRole('checkbox') as HTMLInputElement).checked).toBe(false);expect(f.read).toHaveBeenCalledTimes(2);expect(f.signup).not.toHaveBeenCalled()
})
