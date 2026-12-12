package vn.ishare.chat.dto.response;

import java.util.List;

/** Receipt of the newest message only (BR-M16-15): SENT while nobody else has read it, else SEEN. */
public record ReceiptView(String status, List<ChatPerson> readers) {
	public static final String SENT = "SENT";
	public static final String SEEN = "SEEN";

	public ReceiptView {
		readers = List.copyOf(readers);
	}

	public static ReceiptView of(List<ChatPerson> readers) {
		return new ReceiptView(readers.isEmpty() ? SENT : SEEN, readers);
	}
}
