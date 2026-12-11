import { authCoordinator } from '@/shared/authCoordinator'
import type { VerificationView } from './types'

let receipt: { epoch: string; view: VerificationView } | null = null
export function isVerificationView(value: unknown): value is VerificationView {
  if (value === null || typeof value !== 'object') return false
  const view = value as Record<string, unknown>
  return typeof view.email === 'string' && typeof view.sentAt === 'string' && Number.isFinite(Date.parse(view.sentAt))
    && typeof view.nextResendAt === 'string' && Number.isFinite(Date.parse(view.nextResendAt))
    && (view.delivery === 'SENT' || view.delivery === 'UNCONFIRMED')
}
export function rememberVerificationReceipt(epoch: string | null, view: unknown) {
  if (epoch && authCoordinator.getSession().epoch === epoch && isVerificationView(view)) {
    receipt = { epoch, view: { email: view.email, sentAt: view.sentAt, nextResendAt: view.nextResendAt, delivery: view.delivery } }
  }
}
export function verificationReceipt(epoch: string | null) { return receipt?.epoch === epoch ? receipt.view : null }
authCoordinator.registerCleanup((epoch) => { if (receipt?.epoch === epoch) receipt = null })
