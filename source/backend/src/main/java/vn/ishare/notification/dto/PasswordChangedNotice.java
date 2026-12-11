package vn.ishare.notification.dto;
import java.time.Instant;
public record PasswordChangedNotice(long recipientId,long notificationId,Instant occurredAt) {}
