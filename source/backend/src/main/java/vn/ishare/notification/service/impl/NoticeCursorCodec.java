package vn.ishare.notification.service.impl;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Objects;
import org.springframework.stereotype.Component;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;

/** Encodes and decodes opaque keyset pagination cursors bound to (userId, surface). */
@Component
public class NoticeCursorCodec {

	public record NoticeKey(Instant lastUpdatedAt, long id) {}

	public String encode(Instant lastUpdatedAt, long id, long userId, String surface) {
		Objects.requireNonNull(lastUpdatedAt);
		Objects.requireNonNull(surface);
		String raw = userId + "|" + surface + "|" + lastUpdatedAt.getEpochSecond() + "|"
			+ lastUpdatedAt.getNano() + "|" + id;
		return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
	}

	public NoticeKey decode(String token, long expectedUserId, String expectedSurface) {
		if (token == null || token.isBlank()) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Con trỏ phân trang không hợp lệ");
		}
		try {
			byte[] decoded = Base64.getUrlDecoder().decode(token);
			String[] parts = new String(decoded, StandardCharsets.UTF_8).split("\\|", -1);
			if (parts.length != 5) {
				throw new IllegalArgumentException("Invalid cursor part count");
			}
			long uid = Long.parseLong(parts[0]);
			String surface = parts[1];
			long sec = Long.parseLong(parts[2]);
			int nano = Integer.parseInt(parts[3]);
			long id = Long.parseLong(parts[4]);
			if (uid != expectedUserId || !expectedSurface.equals(surface) || id <= 0) {
				throw new IllegalArgumentException("Cursor owner or surface mismatch");
			}
			return new NoticeKey(Instant.ofEpochSecond(sec, nano), id);
		} catch (RuntimeException ex) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Con trỏ phân trang không hợp lệ");
		}
	}
}
