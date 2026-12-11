import {afterEach,expect,it,vi} from 'vitest'
import {registerGoogle} from './api'
afterEach(()=>vi.restoreAllMocks())
it('sends the opener proof only in an explicit header without cookies, ambient bearer or URL proof',async()=>{
 const fetch=vi.spyOn(globalThis,'fetch').mockResolvedValue(new Response(JSON.stringify({code:200,message:'ok',data:{}}),{status:200}))
 const proof='p'.repeat(43),handle='h'.repeat(43)
 await registerGoogle({continuationHandle:handle,policyVersionId:1,policyAccepted:true,device:'test'},proof)
 const [url,options]=fetch.mock.calls[0];expect(url).toBe('http://localhost:8080/api/v1/auth/register/google');expect(String(url)).not.toContain(proof);expect(options).toMatchObject({credentials:'omit',headers:{'X-OAuth-Proof':proof}});expect((options?.headers as Record<string,string> | undefined)?.Authorization).toBeUndefined();expect(JSON.parse(String(options?.body)).continuationHandle).toBe(handle)
})
