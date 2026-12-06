package vn.ishare.common.service.interfaces;

/** Plain-text transport only; templates, queues and retry policy belong to callers. */
public interface MailGateway {
	void send(String to, String subject, String text);
}
