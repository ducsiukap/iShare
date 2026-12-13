import { describe, expect, it } from 'vitest'
import { ApiError } from '@/shared/api'
import { addEvidence, banRequestMarked, canAct, canOpenRecord, canConfirm, caseErrorKey, emptyDraft, formatConcentration, handlesCaseError, needsRepeatConfirm, reportErrorKey, reportForm } from './model'
import type { CaseView } from './types'

const err = (status: number, data: unknown = null) => new ApiError(status, 'x', data)

function view(over: Partial<CaseView> = {}, allowed: Partial<CaseView['allowedActions']> = {}): CaseView {
  return {
    id: 7, targetType: 'USER', status: 'OPEN', priority: 12, openedAt: '2026-12-10T01:00:00Z', banRequested: false,
    hold: { holderId: 2, holderName: 'Hà', heldByMe: true, expiresAt: '2026-12-10T02:00:00Z', holder: null },
    target: { kind: 'USER', userId: 4, username: 'binh', displayName: 'Bình', status: 'ACTIVE', role: 'USER', avatarUrl: null },
    subject: { userId: 4, username: 'binh', displayName: 'Bình', role: 'USER', warningLevel: 'CLEAN', warningCount: 0, probationEndsAt: null, hasActiveBan: false },
    reports: [], history: [], actions: [],
    allowedActions: {
      canClaim: false, canHideContent: false, canReviewFlag: false, groupActions: [], canBan: true, canConclude: true, canConcludeActionTaken: true,
      banPreview: { previousBans: 0, escalatingDays: 30 },
      warnSubjects: [
        { userId: 9, displayName: 'Minh', role: 'REPORTER', accountRole: 'USER', warningLevel: 'CLEAN', warningCount: 0, atCeiling: false, nextLevel: 'LIGHT', priorWarnings: [], person: { userId: 9, username: 'minh', displayName: 'Minh', avatarUrl: null, status: 'ACTIVE', role: 'USER' } },
        { userId: 4, displayName: 'Bình', role: 'SUBJECT', accountRole: 'USER', warningLevel: 'CLEAN', warningCount: 0, atCeiling: false, nextLevel: 'LIGHT', priorWarnings: [], person: { userId: 4, username: 'binh', displayName: 'Bình', avatarUrl: null, status: 'ACTIVE', role: 'USER' } },
      ],
      ...allowed,
    },
    conclusion: null,
    ...over,
  }
}

describe('caseErrorKey', () => {
  it('tells the four 409 errors apart by data.error', () => {
    for (const code of ['CASE_ALREADY_CONCLUDED', 'CASE_HELD_BY_OTHER', 'BAN_REQUIRED', 'BAN_REQUEST_PENDING']) {
      expect(caseErrorKey(err(409, { error: code }))).toBe(code)
    }
  })
  it('treats a 409 without a known code as CONFLICT', () => {
    expect(caseErrorKey(err(409))).toBe('CONFLICT')
    expect(caseErrorKey(err(409, { error: 'SOMETHING_NEW' }))).toBe('CONFLICT')
  })
  it('maps the other statuses', () => {
    expect(caseErrorKey(err(403))).toBe('ACCESS_DENIED')
    expect(caseErrorKey(err(429))).toBe('RATE_LIMITED')
    expect(caseErrorKey(err(400))).toBe('VALIDATION_FAILED')
    expect(caseErrorKey(err(500))).toBe('UNKNOWN')
    expect(caseErrorKey(new Error('x'))).toBe('UNKNOWN')
  })
})

describe('handlesCaseError and banRequestMarked', () => {
  it('lets the screen show 409 and 429 itself', () => {
    expect(handlesCaseError(err(409))).toBe(true)
    expect(handlesCaseError(err(429))).toBe(true)
    expect(handlesCaseError(err(500))).toBe(false)
  })
  it('reads the flag only when it is exactly true', () => {
    expect(banRequestMarked(err(409, { error: 'BAN_REQUIRED', banRequestMarked: true }))).toBe(true)
    expect(banRequestMarked(err(409, { error: 'BAN_REQUIRED', banRequestMarked: false }))).toBe(false)
    expect(banRequestMarked(err(409))).toBe(false)
  })
})

describe('decision draft', () => {
  it('defaults the warning to the reported person, not to the first listed', () => {
    expect(emptyDraft('WARN', view()).userId).toBe(4)
  })
  it('defaults the ban to the escalating term, or to permanent when that term is permanent anyway', () => {
    expect(emptyDraft('BAN', view()).choice).toBe('ESCALATING')
    expect(emptyDraft('BAN', view({}, { banPreview: { previousBans: 2, escalatingDays: null } })).choice).toBe('PERMANENT')
  })
  it('defaults the conclusion to "Có xử lý", or to "Bác bỏ" while a ban is pending', () => {
    expect(emptyDraft('CONCLUDE', view()).choice).toBe('ACTION_TAKEN')
    expect(emptyDraft('CONCLUDE', view({ banRequested: true }, { canConcludeActionTaken: false })).choice).toBe('DISMISSED')
  })
  it('needs a non-blank reason and the required choice', () => {
    const d = emptyDraft('BAN', view())
    expect(canConfirm(d)).toBe(false)
    expect(canConfirm({ ...d, reason: '   ' })).toBe(false)
    expect(canConfirm({ ...d, reason: 'Tái phạm' })).toBe(true)
    expect(canConfirm({ ...emptyDraft('WARN', view()), userId: null, reason: 'x' })).toBe(false)
    expect(canConfirm({ ...emptyDraft('CONCLUDE', view()), choice: null, reason: 'x' })).toBe(false)
  })
})

describe('canAct', () => {
  it('is true only for an open case you hold', () => {
    expect(canAct(view())).toBe(true)
    expect(canAct(view({ status: 'RESOLVED' }))).toBe(false)
    expect(canAct(view({ hold: { holderId: 3, holderName: 'Khác', heldByMe: false, expiresAt: null, holder: null } }))).toBe(false)
  })
})

describe('formatConcentration and reportErrorKey', () => {
  it('shows two decimals in Vietnamese, and nothing when there is no data', () => {
    expect(formatConcentration(0.5)).toBe('0,50')
    expect(formatConcentration(1)).toBe('1,00')
    expect(formatConcentration(0)).toBe('0,00')
    expect(formatConcentration(null)).toBeNull()
  })
  it('maps report submission errors', () => {
    expect(reportErrorKey(err(409))).toBe('CONFLICT')
    expect(reportErrorKey(err(403))).toBe('ACCESS_DENIED')
    expect(reportErrorKey(err(404))).toBe('NOT_FOUND')
    expect(reportErrorKey(err(500))).toBe('UNKNOWN')
  })
})

const file = (name: string, type: string, size = 100) => new File([new Uint8Array(size)], name, { type })

describe('addEvidence', () => {
  it('keeps valid images up to three and names each refused one with its reason', () => {
    const r = addEvidence([file('a.png', 'image/png')], [
      file('b.jpg', 'image/jpeg'), file('c.gif', 'image/gif'), file('d.webp', 'image/webp'), file('e.png', 'image/png'),
    ])
    expect(r.files.map((f) => f.name)).toEqual(['a.png', 'b.jpg', 'd.webp'])
    expect(r.problems).toEqual([
      { name: 'c.gif', code: 'FILE_TYPE_NOT_ALLOWED' },
      { name: 'e.png', code: 'TOO_MANY' },
    ])
  })
  it('accepts exactly 5 MB and refuses more', () => {
    expect(addEvidence([], [file('ok.png', 'image/png', 5 * 1024 * 1024)]).files).toHaveLength(1)
    expect(addEvidence([], [file('big.png', 'image/png', 5 * 1024 * 1024 + 1)]).problems).toEqual([{ name: 'big.png', code: 'FILE_TOO_LARGE' }])
  })
  it('refuses a PDF', () => {
    expect(addEvidence([], [file('x.pdf', 'application/pdf')]).problems[0].code).toBe('FILE_TYPE_NOT_ALLOWED')
  })
})

describe('reportForm', () => {
  it('sends the fields and every image under the same part name', () => {
    const form = reportForm(4, 'OTHER', 'mô tả', [file('a.png', 'image/png'), file('b.png', 'image/png')])
    expect(form.get('targetType')).toBe('USER')
    expect(form.get('targetId')).toBe('4')
    expect(form.get('reason')).toBe('OTHER')
    expect(form.get('description')).toBe('mô tả')
    expect(form.getAll('evidences')).toHaveLength(2)
  })
  it('leaves the description out when there is none', () => {
    expect(reportForm(4, 'SYSTEMATIC_HARASSMENT', null, []).has('description')).toBe(false)
  })
})

describe('needsRepeatConfirm', () => {
  it('asks again only for someone already warned in this case', () => {
    const base = view().allowedActions.warnSubjects[0]
    expect(needsRepeatConfirm(base)).toBe(false)
    expect(needsRepeatConfirm(undefined)).toBe(false)
    expect(needsRepeatConfirm({ ...base, priorWarnings: [{ issuedByName: 'Hà', reason: 'x', issuedAt: '2026-12-10T01:00:00Z', levelAfter: 'LIGHT' }] })).toBe(true)
  })
})

describe('canOpenRecord', () => {
  const person = (over: Partial<import('./types').PersonRef> = {}): import('./types').PersonRef =>
    ({ userId: 4, username: 'binh', displayName: 'Bình', avatarUrl: null, status: 'ACTIVE', role: 'USER', ...over })
  const mod = { id: 2, role: 'MODERATOR' as const }
  const admin = { id: 1, role: 'ADMIN' as const }

  it('lets staff open an ordinary account, including a banned or deactivated one', () => {
    expect(canOpenRecord(mod, person())).toBe(true)
    expect(canOpenRecord(mod, person({ status: 'BANNED' }))).toBe(true)
    expect(canOpenRecord(admin, person({ status: 'DEACTIVATED' }))).toBe(true)
  })
  it('never links yourself, an Admin or a deleted account', () => {
    expect(canOpenRecord(mod, person({ userId: 2 }))).toBe(false)
    expect(canOpenRecord(admin, person({ userId: 1, role: 'ADMIN' }))).toBe(false)
    expect(canOpenRecord(mod, person({ role: 'ADMIN' }))).toBe(false)
    expect(canOpenRecord(admin, person({ status: 'DELETED' }))).toBe(false)
  })
  it('links a Moderator only for an Admin', () => {
    expect(canOpenRecord(mod, person({ role: 'MODERATOR', userId: 3 }))).toBe(false)
    expect(canOpenRecord(admin, person({ role: 'MODERATOR', userId: 3 }))).toBe(true)
  })
  it('links nothing for someone who is not staff, or when nobody is signed in', () => {
    expect(canOpenRecord({ id: 9, role: 'USER' }, person())).toBe(false)
    expect(canOpenRecord(null, person())).toBe(false)
    expect(canOpenRecord(mod, null)).toBe(false)
  })
})
