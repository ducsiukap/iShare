import { apiFetch } from '@/shared/api'
import type {
  ChatUnreadView,
  GlobalChatMuteRequest,
  MuteStateView,
  NotificationPageView,
  NotificationTarget,
  ReadAllReceipt,
  ReadReceipt,
  UnreadCountView,
} from './types'

export function loadNotifications(surface: 'bell' | 'page', cursor?: string | null) {
  const qs = new URLSearchParams({ surface })
  if (cursor) qs.set('cursor', cursor)
  return apiFetch<NotificationPageView>(`/notifications?${qs.toString()}`)
}

export function getUnreadCount() {
  return apiFetch<UnreadCountView>('/notifications/unread-count')
}

export function markNotificationRead(notificationId: number) {
  return apiFetch<ReadReceipt>(`/notifications/${notificationId}/read`, { method: 'POST' })
}

export function markAllNotificationsRead() {
  return apiFetch<ReadAllReceipt>('/notifications/read-all', { method: 'POST' })
}

export function resolveNotificationTarget(notificationId: number) {
  return apiFetch<NotificationTarget>(`/notifications/${notificationId}/target`)
}

export function respondToProposal(proposalId: number, choice: 'accept' | 'decline') {
  return apiFetch<unknown>(`/me/proposals/${proposalId}/${choice}`, { method: 'POST' })
}

export function getChatUnreadCount() {
  return apiFetch<ChatUnreadView>('/notifications/chat-unread-count')
}

export function getPostMute(postId: number) {
  return apiFetch<MuteStateView>(`/posts/${postId}/mute`)
}

export function mutePost(postId: number) {
  return apiFetch<MuteStateView>(`/posts/${postId}/mute`, { method: 'PUT' })
}

export function unmutePost(postId: number) {
  return apiFetch<MuteStateView>(`/posts/${postId}/mute`, { method: 'DELETE' })
}

export function muteConversation(conversationId: number) {
  return apiFetch<MuteStateView>(`/conversations/${conversationId}/mute`, { method: 'PUT' })
}

export function unmuteConversation(conversationId: number) {
  return apiFetch<MuteStateView>(`/conversations/${conversationId}/mute`, { method: 'DELETE' })
}

export function getGlobalChatMute() {
  return apiFetch<MuteStateView>('/me/notification-settings')
}

export function setGlobalChatMute(allChatMuted: boolean) {
  const body: GlobalChatMuteRequest = { allChatMuted }
  return apiFetch<MuteStateView>('/me/notification-settings', {
    method: 'PUT',
    body: JSON.stringify(body),
  })
}
