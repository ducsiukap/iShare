package vn.ishare.notification.dto;
import java.time.Instant;
public record GoogleLinkedNotice(long recipientId,long notificationId,Instant occurredAt) {}
