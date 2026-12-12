import {toastManager} from '@/shared/ui/toastManager'
import {act,cleanup,fireEvent,render,screen} from '@testing-library/react'
import {afterEach,expect,it,vi} from 'vitest'
import {ToastHost} from '@/shared/ui'
import {LogoutFeedback} from './components/LogoutFeedback'
import {logoutWithFeedback} from './logoutFeedback'
const f=vi.hoisted(()=>({logout:vi.fn(),retry:vi.fn(),drop:vi.fn()}))
vi.mock('@/shared/authCoordinator',()=>({authCoordinator:{logout:f.logout,retryLogout:f.retry,discardLogoutRetry:f.drop,canRetryLogout:()=>true,subscribe:()=>()=>{},getSession:()=>({status:'guest'})}}))
afterEach(()=>{cleanup();vi.restoreAllMocks()})
it('distinguishes unknown remote result and offers only a manual retry',async()=>{
 f.logout.mockResolvedValue({remote:'unconfirmed',local:'cleared'});f.retry.mockResolvedValue({remote:'revoked',local:'cleared'})
 render(<ToastHost><LogoutFeedback/></ToastHost>);await act(async()=>{await logoutWithFeedback()})
 expect(screen.getByText(/Chưa xác nhận kết thúc phiên trên máy chủ/)).toBeTruthy()
 expect(f.retry).not.toHaveBeenCalled();await act(async()=>{fireEvent.click(screen.getByRole('button',{name:'Thử lại'}))})
 expect(screen.getByText('Đã đăng xuất và kết thúc phiên trên máy chủ.').closest('.is-toast')).toBeTruthy();expect(document.querySelector('.user-logout-feedback')).toBeNull();expect(f.retry).toHaveBeenCalledOnce();expect(screen.getByText('Đã đăng xuất và kết thúc phiên trên máy chủ.')).toBeTruthy()
})

it('uses a five-second success toast and releases retry state when dismissed',async()=>{
 const add=vi.spyOn(toastManager,'add')
 f.logout.mockResolvedValue({remote:'revoked',local:'cleared'})
 render(<ToastHost><LogoutFeedback/></ToastHost>);await act(async()=>{await logoutWithFeedback()})
 expect(add).toHaveBeenCalledWith(expect.objectContaining({type:'success',timeout:5000,actionProps:undefined}))
 expect(document.querySelector('.is-alert')).toBeNull()
 fireEvent.click(screen.getByLabelText('Đóng thông báo'))
 expect(f.drop).toHaveBeenCalled()
})
it('keeps an unconfirmed logout persistent without automatic retry',async()=>{
 const add=vi.spyOn(toastManager,'add');f.retry.mockClear()
 f.logout.mockResolvedValue({remote:'unconfirmed',local:'cleared'})
 render(<ToastHost><LogoutFeedback/></ToastHost>);await act(async()=>{await logoutWithFeedback()})
 expect(add).toHaveBeenCalledWith(expect.objectContaining({type:'warning',timeout:0,actionProps:expect.objectContaining({children:'Thử lại'})}))
 expect(f.retry).not.toHaveBeenCalled()
})
