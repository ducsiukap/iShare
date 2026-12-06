package vn.ishare.common.integration.mail;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import vn.ishare.common.config.properties.MailSenderProperties;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.service.interfaces.MailGateway;

/** Sends once via the Spring-configured SMTP transport, with no startup I/O. */
@Service
public class SmtpMailGateway implements MailGateway {
	private final JavaMailSender sender;
	private final MailSenderProperties properties;

	public SmtpMailGateway(JavaMailSender sender, MailSenderProperties properties) {
		this.sender = sender;
		this.properties = properties;
	}

	@Override public void send(String to, String subject, String text) {
		if (to == null || to.isBlank() || hasLineBreak(to) || subject == null
			|| hasLineBreak(subject) || text == null) throw new BusinessException(CommonErrorCode.BAD_REQUEST);
		try {
			new InternetAddress(to, true).validate();
		} catch (MessagingException error) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST);
		}
		try {
			var message = sender.createMimeMessage();
			var helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
			helper.setFrom(properties.fromAddress(), properties.fromName());
			helper.setTo(to);
			helper.setSubject(subject);
			helper.setText(text, false);
			sender.send(message);
		} catch (MessagingException | UnsupportedEncodingException | MailException error) {
			// Provider diagnostics may contain addresses or credentials; expose only a safe transport error.
			throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE);
		}
	}

	private static boolean hasLineBreak(String value) {
		return value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0;
	}
}
