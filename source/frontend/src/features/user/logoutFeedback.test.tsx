import {act,cleanup,fireEvent,render,screen} from '@testing-library/react'
import {afterEach,expect,it,vi} from 'vitest'
import {LogoutFeedback} from './components/LogoutFeedback'
import {logoutWithFeedback} from './logoutFeedback'
const f=vi.hoisted(()=>({logout:vi.fn(),retry:vi.fn(),drop:vi.fn()}))
vi.mock('@/shared/authCoordinator',()=>({authCoordinator:{logout:f.logout,retryLogout:f.retry,discardLogoutRetry:f.drop,canRetryLogout:()=>true,subscribe:()=>()=>{},getSession:()=>({status:'guest'})}}))
afterEach(()=>cleanup())
it('distinguishes unknown remote result and offers only a manual retry',async()=>{
 f.logout.mockResolvedValue({remote:'unconfirmed',local:'cleared'});f.retry.mockResolvedValue({remote:'revoked',local:'cleared'})
 render(<LogoutFeedback/>);await act(async()=>{await logoutWithFeedback()})
 expect(screen.getByText(/Chưa xác nhận kết thúc phiên trên máy chủ/)).toBeTruthy()
 expect(f.retry).not.toHaveBeenCalled();await act(async()=>{fireEvent.click(screen.getByRole('button',{name:'Thử lại'}))})
 expect(f.retry).toHaveBeenCalledOnce();expect(screen.getByText('Đã đăng xuất và kết thúc phiên trên máy chủ.')).toBeTruthy()
})
