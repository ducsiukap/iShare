import { expect, it } from 'vitest'
import { sanitizeNext, accessDestination } from './accessRouter'
it('rejects external, nested, control and auth-loop destinations', () => {
 for (const raw of ['%252f%252fevil.example','%255c%255cevil.example','//evil.example','https://evil.example','/a\\b','/%0aevil','/login?next=/','/register/setup','/verify-email#token=x']) expect(sanitizeNext(raw)).toBe('/')
 expect(sanitizeNext('/settings')).toBe('/settings')
})
it('uses next only for APP', () => {
 expect(accessDestination('APP','/settings')).toBe('/settings')
 expect(accessDestination('VERIFY_EMAIL','/settings')).toBe('/register/verify')
 expect(accessDestination('SETUP','/settings')).toBe('/register/setup')
 expect(accessDestination('BANNED','/settings')).toBe('/banned')
 expect(accessDestination('POLICY','/settings')).toBe('/')
})
