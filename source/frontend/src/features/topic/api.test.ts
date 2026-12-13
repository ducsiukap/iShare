import { describe, expect, it } from 'vitest'
import type { PagedResult } from '@/shared/api'
import { mergeTagRowInPage, normalizeTagQuery, normalizeTagReason } from './api'
import type { ModTagItem } from './types'

describe('topic mod tag helpers', () => {
  it('normalizes tag query by trimming whitespace and leading hashes', () => {
    expect(normalizeTagQuery('  #bayes  ')).toBe('bayes')
    expect(normalizeTagQuery('##xácsuất')).toBe('xácsuất')
    expect(normalizeTagQuery('   ###   ')).toBe('')
    expect(normalizeTagQuery('')).toBe('')
  })

  it('normalizes optional reason to trimmed string or null', () => {
    expect(normalizeTagReason(undefined)).toBeNull()
    expect(normalizeTagReason('')).toBeNull()
    expect(normalizeTagReason('   ')).toBeNull()
    expect(normalizeTagReason('  Tag nhiễu tìm kiếm  ')).toBe('Tag nhiễu tìm kiếm')
  })

  it('merges updated tag status into cached page while preserving postCount', () => {
    const page: PagedResult<ModTagItem> = {
      items: [
        { id: 101, name: 'abc', status: 'ACTIVE', postCount: 2 },
        { id: 102, name: 'bayes', status: 'ACTIVE', postCount: 3 },
      ],
      page: 0,
      size: 20,
      totalItems: 2,
      totalPages: 1,
    }

    const updated = mergeTagRowInPage(page, { id: 101, name: 'abc', status: 'DISABLED' })

    expect(updated?.items).toEqual([
      { id: 101, name: 'abc', status: 'DISABLED', postCount: 2 },
      { id: 102, name: 'bayes', status: 'ACTIVE', postCount: 3 },
    ])
  })

  it('returns the same page reference when updated tag is not in the page', () => {
    const page: PagedResult<ModTagItem> = {
      items: [{ id: 102, name: 'bayes', status: 'ACTIVE', postCount: 3 }],
      page: 0,
      size: 20,
      totalItems: 1,
      totalPages: 1,
    }

    expect(mergeTagRowInPage(page, { id: 999, name: 'other', status: 'DISABLED' })).toBe(page)
  })
})
