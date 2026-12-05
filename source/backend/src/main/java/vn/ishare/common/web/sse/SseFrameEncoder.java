package vn.ishare.common.web.sse;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectWriter;
import tools.jackson.databind.SerializationFeature;
import vn.ishare.common.config.properties.SseProperties;
import vn.ishare.common.dto.sse.SseMessage;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;

/** Serializes once before fan-out. The byte limit includes event/data fields and the final blank line. */
public final class SseFrameEncoder {
	private final ObjectWriter writer;
	private final int maxBytes;

	public SseFrameEncoder(ObjectMapper mapper, SseProperties properties) {
		writer = mapper.writer().without(SerializationFeature.INDENT_OUTPUT);
		maxBytes = properties.maxEventBytes();
	}

	public EncodedSseFrame encode(SseMessage<?> message) {
		Objects.requireNonNull(message, "SSE message không được null");
		try {
			// Event names are ASCII by contract; check before allocating a potentially large UTF-8 copy.
			if (message.type().length() > maxBytes) throw new FrameLimitExceeded();
			BoundedFrameOutput output = new BoundedFrameOutput(maxBytes);
			output.ascii("event:");
			output.ascii(message.type());
			output.ascii("\ndata:");
			writer.writeValue(new JsonDataOutput(output), message.data());
			output.ascii("\n\n");
			return new EncodedSseFrame(output.toByteArray());
		} catch (RuntimeException failure) {
			for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
				if (cause instanceof FrameLimitExceeded) {
					throw new BusinessException(CommonErrorCode.PAYLOAD_TOO_LARGE,
						"Sự kiện SSE vượt dung lượng cho phép");
				}
			}
			// Do not expose serializer diagnostics that might contain DTO values.
			throw new IllegalArgumentException("Không thể mã hóa dữ liệu SSE thành JSON");
		}
	}

	private static final class BoundedFrameOutput extends OutputStream {
		private final ByteArrayOutputStream buffer;
		private final int limit;

		BoundedFrameOutput(int limit) {
			this.limit = limit;
			buffer = new ByteArrayOutputStream(Math.min(limit, 1024));
		}

		@Override public void write(int value) {
			reserve(1);
			buffer.write(value);
		}

		@Override public void write(byte[] bytes, int offset, int length) {
			Objects.checkFromIndexSize(offset, length, bytes.length);
			reserve(length);
			buffer.write(bytes, offset, length);
		}

		void ascii(String value) {
			reserve(value.length());
			byte[] bytes = value.getBytes(StandardCharsets.US_ASCII);
			write(bytes, 0, bytes.length);
		}

		byte[] toByteArray() { return buffer.toByteArray(); }
		private void reserve(int size) {
			if (size > limit - buffer.size()) throw new FrameLimitExceeded();
		}
	}

	/** Preserve valid multiline JSON as SSE data lines, including serializers that emit CR/LF whitespace. */
	private static final class JsonDataOutput extends OutputStream {
		private final BoundedFrameOutput output;
		private boolean previousCarriageReturn;

		JsonDataOutput(BoundedFrameOutput output) { this.output = output; }

		@Override public void write(int value) {
			int octet = value & 0xff;
			if (octet == '\r' || octet == '\n') {
				if (octet != '\n' || !previousCarriageReturn) output.ascii("\ndata:");
				previousCarriageReturn = octet == '\r';
			} else {
				previousCarriageReturn = false;
				output.write(octet);
			}
		}

		@Override public void write(byte[] bytes, int offset, int length) {
			Objects.checkFromIndexSize(offset, length, bytes.length);
			int start = offset;
			for (int i = offset; i < offset + length; i++) {
				if (bytes[i] == '\r' || bytes[i] == '\n') {
					output.write(bytes, start, i - start);
					write(bytes[i]);
					start = i + 1;
				} else {
					previousCarriageReturn = false;
				}
			}
			output.write(bytes, start, offset + length - start);
		}
	}

	private static final class FrameLimitExceeded extends RuntimeException {
		FrameLimitExceeded() { super(null, null, false, false); }
	}
}
