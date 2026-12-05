package vn.ishare.common.web.sse;

import java.io.IOException;

/** Immutable, already framed UTF-8 snapshot; the private buffer is shared safely across recipients. */
public final class EncodedSseFrame {
	private static final EncodedSseFrame HEARTBEAT = new EncodedSseFrame(new byte[] {':', '\n', '\n'});
	private final byte[] bytes;

	EncodedSseFrame(byte[] bytes) { this.bytes = bytes; }
	public int byteSize() { return bytes.length; }
	boolean writeTo(ManagedSseEmitter emitter) throws IOException { return emitter.writeEncoded(bytes); }

	/** Smallest SSE comment. EventSource ignores it; it does not dispatch a business event. */
	static EncodedSseFrame heartbeat() { return HEARTBEAT; }
}
