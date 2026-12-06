package vn.ishare.common.util.pagination;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.Objects;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;

/** Versioned time/ID keyset codec. Encoding is not a signature or an authorization check. */
public final class Cursors {
	private static final int MAX_LENGTH = 128;
	private Cursors() { }

	public record Position(Instant time, long id) {
		public Position {
			Objects.requireNonNull(time);
			if (id <= 0) throw new IllegalArgumentException("Cursor ID must be positive");
		}
	}

	public static String encode(Instant time, long id) {
		Position position = new Position(time, id);
		String payload = "v1|" + position.time() + "|" + position.id();
		return Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
	}

	/** Rejects unknown versions, noncanonical encodings and parser errors with a safe 400. */
	public static Position decode(String cursor) {
		if (cursor == null || cursor.isEmpty() || cursor.length() > MAX_LENGTH
			|| !cursor.matches("[A-Za-z0-9_-]+")) throw invalidCursor();
		try {
			String payload = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
			String[] fields = payload.split("\\|", -1);
			if (fields.length != 3 || !fields[0].equals("v1") || !fields[2].matches("[1-9][0-9]*")) {
				throw invalidCursor();
			}
			Position position = new Position(Instant.parse(fields[1]), Long.parseLong(fields[2]));
			// Also rejects alternate Base64 trailing bits, malformed UTF-8 and alternate spellings.
			if (!encode(position.time(), position.id()).equals(cursor)) throw invalidCursor();
			return position;
		} catch (IllegalArgumentException | DateTimeParseException error) {
			throw invalidCursor();
		}
	}

	private static BusinessException invalidCursor() {
		return new BusinessException(CommonErrorCode.BAD_REQUEST, "Con trỏ phân trang không hợp lệ");
	}
}
