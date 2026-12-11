import type { AuthView } from './types'
import { verifyEmailProof, installNewSession } from './api'
import { captureGeneration } from '@/shared/auth'

export function createVerificationFlow(deps: {
  request: (proof: string) => Promise<AuthView>
  install: (auth: AuthView, generation: number) => Promise<boolean>
  capture: () => number
}) {
  const attempts = new Map<string, Promise<boolean>>()
  return { consume(proof: string) {
    const existing = attempts.get(proof)
    if (existing) return existing
    const generation = deps.capture()
    const pending = deps.request(proof).then((auth) => deps.install(auth, generation))
    attempts.set(proof, pending)
    return pending
  } }
}
export const verificationFlow = createVerificationFlow({ request: verifyEmailProof, install: installNewSession, capture: captureGeneration })

// Ephemeral per-navigation entry cache; never browser storage, query cache or diagnostic output.
const entries = new Map<string, string | null>()
export function captureVerificationProof(entry: string, href: string, replace: (safePath: string) => void): string | null {
  if (entries.has(entry)) return entries.get(entry) ?? null
  const url = new URL(href)
  const fragments = new URLSearchParams(url.hash.slice(1))
  const tokens = [...url.searchParams.getAll('token'), ...fragments.getAll('token')]
  const proof = tokens.length === 1 && /^[A-Za-z0-9_-]{43}$/.test(tokens[0]) ? tokens[0] : null
  if (tokens.length) replace(url.pathname === '/register/verify' ? '/register/verify' : '/verify-email')
  entries.set(entry, proof)
  return proof
}
