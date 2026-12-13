package vn.ishare.notification.service.impl;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.notification.dto.EmailClaim;
import vn.ishare.notification.dto.PlainMail;
import vn.ishare.notification.enums.EmailEventType;

@Component
public class EmailTemplateRenderer {

	public PlainMail render(EmailClaim claim) {
		PlainMail mail = switch (claim.type()) {
			case PASSWORD_CHANGED -> new PlainMail(
				"iShare — Mật khẩu đã được thay đổi",
				"Mật khẩu đã được thay đổi lúc " + claim.occurredAt()
					+ ". Nếu bạn không thực hiện thao tác này, hãy kiểm tra bảo mật tài khoản iShare của bạn.");
			case GOOGLE_LINKED -> new PlainMail(
				"iShare — Tài khoản Google đã được liên kết",
				"Tài khoản Google đã được liên kết lúc " + claim.occurredAt()
					+ ". Nếu bạn không thực hiện thao tác này, hãy kiểm tra bảo mật tài khoản iShare của bạn.");
			case DELETION_WARNING -> {
				Instant cycle = claim.lifecycleCycle() != null ? claim.lifecycleCycle() : claim.occurredAt();
				Instant deadline = cycle.plus(Duration.ofDays(14));
				yield new PlainMail(
					"iShare — Cảnh báo trước khi xóa tài khoản",
					"Tài khoản của bạn sẽ hết thời hạn kích hoạt lại lúc " + deadline
						+ ". Vui lòng kích hoạt lại tài khoản trước thời hạn này nếu bạn muốn tiếp tục sử dụng.");
			}
			case BANNED -> {
				String safeLink = validateHttpsAppealLink(claim.appealLink());
				String body = safeLink != null
					? "Tài khoản iShare của bạn đã bị khóa. Bạn có thể gửi khiếu nại tại: " + safeLink
					: "Tài khoản iShare của bạn đã bị khóa.";
				yield new PlainMail("iShare — Thông báo khóa tài khoản", body);
			}
			case UNBANNED -> new PlainMail(
				"iShare — Tài khoản đã được mở khóa",
				"Tài khoản iShare của bạn đã được mở khóa lúc " + claim.occurredAt() + ".");
			case BAN_APPEAL_CONCLUDED -> new PlainMail(
				"iShare — Kết quả khiếu nại khóa tài khoản",
				"Khiếu nại khóa tài khoản iShare của bạn đã có kết quả lúc " + claim.occurredAt()
					+ ". Vui lòng đăng nhập để xem chi tiết.");
		};
		assertSafeSubject(mail.subject());
		return mail;
	}

	public static void assertSafeSubject(String subject) {
		if (subject == null || subject.isBlank() || subject.indexOf('\r') >= 0 || subject.indexOf('\n') >= 0) {
			throw new IllegalArgumentException("Email subject contains invalid control characters");
		}
	}

	public static @Nullable String validateHttpsAppealLink(@Nullable String appealLink) {
		if (appealLink == null || appealLink.isBlank()) {
			return null;
		}
		String trimmed = appealLink.trim();
		if (trimmed.startsWith("/") && !trimmed.startsWith("//")) {
			return trimmed;
		}
		URI uri = URI.create(trimmed);
		if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getHost().isBlank()) {
			throw new IllegalArgumentException("Appeal link must be an HTTPS URL with a valid host");
		}
		return uri.toString();
	}
}
