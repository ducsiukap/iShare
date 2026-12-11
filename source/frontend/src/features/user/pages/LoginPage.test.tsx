import { act,cleanup,fireEvent,render,screen } from '@testing-library/react'
import { afterEach,beforeEach,expect,it,vi } from 'vitest'
import { MemoryRouter,Route,Routes } from 'react-router'
import LoginPage from './LoginPage'
import { ApiError } from '@/shared/api'
const f=vi.hoisted(()=>({login:vi.fn(),invalidate:vi.fn(),generation:1}))
vi.mock('../api',()=>({loginWithPassword:f.login}))
vi.mock('@/shared/auth',()=>({captureGeneration:()=>f.generation,invalidateGeneration:f.invalidate}))
beforeEach(()=>{f.login.mockResolvedValue({access:{destination:'APP'}})})
afterEach(()=>{cleanup();vi.resetAllMocks()})
function page(){render(<MemoryRouter initialEntries={['/login?next=%2Fsettings']}><Routes><Route path='/login' element={<LoginPage/>}/><Route path='/settings' element={<div>settings target</div>}/></Routes></MemoryRouter>)}
async function submit(){fireEvent.change(screen.getByLabelText('Email'),{target:{value:'member@example.test'}});fireEvent.change(screen.getByLabelText('Mật khẩu'),{target:{value:'short'}});await act(async()=>{fireEvent.click(screen.getByRole('button',{name:'Đăng nhập'}))})}
it('accepts legacy short passwords and returns to a safe APP destination',async()=>{page();await submit();expect(f.login).toHaveBeenCalledWith('member@example.test','short');expect(await screen.findByText('settings target')).toBeTruthy()})
it('shows typed reactivation handoff while retaining email',async()=>{f.login.mockRejectedValue(new ApiError(403,'ignored',{accountStatus:'DEACTIVATED'}));page();await submit();expect(screen.getByRole('link',{name:'Kích hoạt lại tài khoản'})).toBeTruthy();expect((screen.getByLabelText('Email') as HTMLInputElement).value).toBe('member@example.test')})
it('invalidates a pending request on departure',async()=>{f.login.mockReturnValue(new Promise(()=>{}));const view=render(<MemoryRouter><LoginPage/></MemoryRouter>);await submit();view.unmount();expect(f.invalidate).toHaveBeenCalledOnce()})
