package vn.ishare.notification.dto;

import java.util.List;

public record DeliveryBatch(List<DeliveryReceipt> receipts) {
	public List<DeliveryReceipt> delivered() {
		return receipts.stream().filter(DeliveryReceipt::delivered).toList();
	}
}
