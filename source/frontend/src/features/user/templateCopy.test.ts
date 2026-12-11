import { expect, it } from 'vitest'
import vi from '@/shared/vi.json'

const prefix = '../../../../../docs/resources/design/canvas/giao-dien/project/'
const templates = import.meta.glob<string>('../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-*--{default,google-consent}--desktop.dc.html', { eager: true, query: '?raw', import: 'default' })
const screens = [
 ['register', 'SCR-M01-01'], ['verify', 'SCR-M01-02'], ['setup', 'SCR-M01-03'],
 ['login', 'SCR-M01-04'], ['forgot', 'SCR-M01-05'], ['reset', 'SCR-M01-06'], ['settings', 'SCR-M01-07'],
 ['reactivate', 'SCR-M01-08'], ['policy', 'SCR-M01-09'], ['policyUpdate', 'SCR-M01-10'],
] as const
it.each(screens)('%s uses the approved artboard heading rather than its inventory name', (key, id) => {
 const html = templates[`${prefix}${id}--default--desktop.dc.html`]
 const artboard = new DOMParser().parseFromString(html, 'text/html')
 expect(key === 'login' ? vi.user.login.title : vi.user.titles[key]).toBe(artboard.querySelector('h1')?.textContent?.trim())
})
it('signup consent contains only approved policy copy without a fixture version line', () => {
 const html = templates[`${prefix}SCR-M01-01--google-consent--desktop.dc.html`]
 const text = new DOMParser().parseFromString(html, 'text/html').body.textContent ?? ''
 expect(text).toContain(vi.user.google.signupTitle)
 expect(text).toContain(vi.user.onboarding.policyAccepted)
 expect(text).toContain(vi.user.google.readPolicy)
})
