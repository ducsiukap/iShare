package vn.ishare.notification.service.impl;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.ishare.common.dto.sse.SseMessage;
import vn.ishare.common.service.interfaces.SseService;
import vn.ishare.notification.dto.DeliveryReceipt;

@Component
public class NotificationPushDispatcher {

	private final SseService sse;

	public NotificationPushDispatcher(SseService sse) {
		this.sse = sse;
	}

	public void dispatchAfterCommit(DeliveryReceipt receipt) {
		if (!receipt.delivered()) {
			return;
		}
		runAfterCommit(() -> sendPair(receipt.recipientId(), receipt.notificationId(), receipt.unreadCount()));
	}

	public void dispatchBatchAfterCommit(List<DeliveryReceipt> receipts) {
		List<DeliveryReceipt> delivered = receipts.stream().filter(DeliveryReceipt::delivered).toList();
		if (delivered.isEmpty()) {
			return;
		}
		runAfterCommit(() -> {
			for (DeliveryReceipt receipt : delivered) {
				sendPair(receipt.recipientId(), receipt.notificationId(), receipt.unreadCount());
			}
		});
	}

	public void sendNow(long recipientId, long notificationId, long unreadCount) {
		sendPair(recipientId, notificationId, unreadCount);
	}

	private void sendPair(long recipientId, Long notificationId, long unreadCount) {
		sse.send(recipientId, new SseMessage<>("notification.created", Map.of("notificationId", notificationId)));
		sse.send(recipientId, new SseMessage<>("notification.unread-count", Map.of("unreadCount", unreadCount)));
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
