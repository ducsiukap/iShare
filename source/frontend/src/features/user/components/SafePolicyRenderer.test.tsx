import { afterEach, describe, expect, it } from 'vitest'
import { cleanup, render, screen } from '@testing-library/react'
import { SafePolicyRenderer } from './SafePolicyRenderer'
import { policyHeadings } from '../policyDocument'

afterEach(cleanup)
describe('safe policy document', () => {
  it('renders HTML and unsafe Markdown as inert text with unique generated heading ids', () => {
    const content = '# Privacy\n<script>alert(1)</script>\n[unsafe](javascript:alert(2))\n# Privacy\n<img src=x onerror=alert(3)>'
    const { container } = render(<SafePolicyRenderer content={content} versionId={7} />)
    expect(container.querySelector('script,img,a')).toBeNull()
    expect(container.textContent).toContain('<script>alert(1)</script>')
    const headings = screen.getAllByRole('heading')
    expect(new Set(headings.map((h) => h.id)).size).toBe(2)
    expect(policyHeadings(content, 7).map((h) => h.id)).toEqual(headings.map((h) => h.id))
  })
})
