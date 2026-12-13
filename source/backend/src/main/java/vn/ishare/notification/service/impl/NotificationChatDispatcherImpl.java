package vn.ishare.notification.service.impl;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.ishare.common.dto.sse.SseMessage;
import vn.ishare.common.service.interfaces.SseService;
import vn.ishare.notification.dto.response.ChatPopupView;
import vn.ishare.notification.dto.response.PublicActorView;
import vn.ishare.notification.entity.NotificationSetting;
import vn.ishare.notification.repository.MutedConversationRepository;
import vn.ishare.notification.repository.NotificationSettingRepository;
import vn.ishare.notification.service.interfaces.NotificationChatDispatcher;
import vn.ishare.notification.spi.NotificationUserPort;
import vn.ishare.user.enums.AccountStatus;

@Service
public class NotificationChatDispatcherImpl implements NotificationChatDispatcher {

	private final SseService sse;
	private final NotificationSettingRepository settings;
	private final MutedConversationRepository mutedConversations;
	private final NotificationUserPort userPort;

	public NotificationChatDispatcherImpl(
		SseService sse,
		NotificationSettingRepository settings,
		MutedConversationRepository mutedConversations,
		NotificationUserPort userPort) {
		this.sse = sse;
		this.settings = settings;
		this.mutedConversations = mutedConversations;
		this.userPort = userPort;
	}

	@Override
	public void dispatchChatReceived(
		long recipientId,
		long conversationId,
		long senderId,
		String preview,
		long unreadConversations) {
		var ctx = userPort.deliveryContext(recipientId);
		if (ctx.isEmpty() || ctx.get().accountStatus() != AccountStatus.ACTIVE) {
			return;
		}
		boolean allMuted = settings.findByUserId(recipientId)
			.map(NotificationSetting::isAllChatMuted)
			.orElse(false);
		boolean convMuted = mutedConversations.existsByUserIdAndConversationId(recipientId, conversationId);

		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("conversationId", conversationId);
		payload.put("unreadConversations", Math.max(0L, unreadConversations));
		if (!allMuted && !convMuted && senderId != recipientId) {
			PublicActorView sender = toActorView(senderId);
			payload.put("popup", new ChatPopupView(
				conversationId,
				0L,
				sender.displayName(),
				sender.avatarUrl(),
				preview != null ? preview : ""));
		} else {
			payload.put("popup", null);
		}
		runAfterCommit(() -> sse.send(recipientId, new SseMessage<>("notification.chat", payload)));
	}

	@Override
	public void dispatchChatCountChanged(long recipientId, long unreadConversations) {
		var ctx = userPort.deliveryContext(recipientId);
		if (ctx.isEmpty() || ctx.get().accountStatus() != AccountStatus.ACTIVE) {
			return;
		}
		Map<String, Object> payload = Map.of("unreadConversations", Math.max(0L, unreadConversations));
		runAfterCommit(() -> sse.send(recipientId, new SseMessage<>("notification.chat", payload)));
	}

	private PublicActorView toActorView(long senderId) {
		var found = userPort.publicActors(Set.of(senderId), null).get(senderId);
		if (found == null || found.deleted()) {
			return new PublicActorView(0L, "Người dùng đã xoá", null, true, false);
		}
		return new PublicActorView(found.userId(), found.displayName(), found.avatarUrl(), false, found.deactivated());
	}

	private void runAfterCommit(Runnable action) {
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					action.run();
				}
			});
		} else {
			action.run();
		}
	}
}
