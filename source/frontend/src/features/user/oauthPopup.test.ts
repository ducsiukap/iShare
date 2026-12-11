import {afterEach,expect,it,vi} from 'vitest'
import {isExpectedOAuthMessage,beginGooglePopup} from './oauthPopup'
const popup={} as Window, other={} as Window
const auth={accessToken:'access',refreshToken:'refresh',accessExpiresAt:'2099-01-01T00:00:00Z',refreshExpiresAt:'2099-02-01T00:00:00Z',user:{id:1,username:null,displayName:null,avatarUrl:null,role:'USER'},access:{destination:'SETUP',policyVersionId:null}}
const data={requestId:'attempt-a',kind:'SIGNUP_REQUIRED',continuationHandle:'a'.repeat(43)}
it('rejects wrong source, origin and request id',()=>{
 expect(isExpectedOAuthMessage({origin:'http://localhost:8080',source:other,data},popup,'http://localhost:8080','attempt-a')).toBe(false)
 expect(isExpectedOAuthMessage({origin:'https://evil.example',source:popup,data},popup,'http://localhost:8080','attempt-a')).toBe(false)
 expect(isExpectedOAuthMessage({origin:'http://localhost:8080',source:popup,data},popup,'http://localhost:8080','other')).toBe(false)
})
it('fully validates each wire outcome',()=>{
 const check=(data:unknown)=>isExpectedOAuthMessage({origin:'http://localhost:8080',source:popup,data},popup,'http://localhost:8080','attempt-a')
 expect(check(data)).toBe(true);expect(check({...data,continuationHandle:'bad'})).toBe(false)
 expect(check({requestId:'attempt-a',kind:'AUTHENTICATED',auth})).toBe(true)
 expect(check({requestId:'attempt-a',kind:'AUTHENTICATED',auth:{...auth,user:{id:-1}}})).toBe(false)
 expect(check({requestId:'attempt-a',kind:'FAILED',httpStatus:403,data:{accountStatus:'DEACTIVATED'}})).toBe(true)
 expect(check({requestId:'attempt-a',kind:'FAILED',httpStatus:200,data:null})).toBe(false)
 expect(check({requestId:'attempt-a',kind:'FAILED',httpStatus:401,data:{token:'secret'}})).toBe(false)
})

afterEach(()=>{vi.restoreAllMocks();vi.unstubAllGlobals();vi.useRealTimers()})
it('settles once from the exact popup and does not place the opener proof in its URL',async()=>{
 const fake={closed:false,close:vi.fn(),location:{href:''}} as unknown as Window
 vi.spyOn(window,'open').mockReturnValue(fake)
 const attempt=beginGooglePopup();await vi.waitFor(()=>expect(fake.location.href).toContain('/oauth2/authorization/google'))
 const id=new URL(fake.location.href).searchParams.get('requestId')!
 const event=new MessageEvent('message',{origin:'http://localhost:8080',data:{requestId:id,kind:'SIGNUP_REQUIRED',continuationHandle:'a'.repeat(43)}});Object.defineProperty(event,'source',{value:fake});window.dispatchEvent(event)
 const result=await attempt.result;expect(result.outcome.kind).toBe('SIGNUP_REQUIRED');expect(result.browserProof).toHaveLength(43);expect(fake.location.href).not.toContain(result.browserProof);expect(fake.close).toHaveBeenCalledOnce()
 window.dispatchEvent(event);expect(fake.close).toHaveBeenCalledOnce()
})
it('cancels explicitly without another OAuth request',async()=>{
 const fake={closed:false,close:vi.fn(),location:{href:''}} as unknown as Window;vi.spyOn(window,'open').mockReturnValue(fake)
 const attempt=beginGooglePopup();attempt.cancel();expect((await attempt.result).outcome.kind).toBe('CANCELLED');expect(window.open).toHaveBeenCalledOnce()
})

it('closes safely if the browser denies digest synchronously',async()=>{
 const fake={closed:false,close:vi.fn(),location:{href:''}} as unknown as Window;vi.spyOn(window,'open').mockReturnValue(fake)
 vi.spyOn(crypto.subtle,'digest').mockImplementation(()=>{throw new DOMException('denied','SecurityError')})
 const attempt=beginGooglePopup();expect((await attempt.result).outcome.kind).toBe('BLOCKED');expect(fake.close).toHaveBeenCalledOnce()
})
it('times out once without automatically reopening the provider',async()=>{
 vi.useFakeTimers();const fake={closed:false,close:vi.fn(),location:{href:''}} as unknown as Window;vi.spyOn(window,'open').mockReturnValue(fake)
 const attempt=beginGooglePopup();vi.advanceTimersByTime(120_000);expect((await attempt.result).outcome.kind).toBe('TIMEOUT');expect(window.open).toHaveBeenCalledOnce()
})
