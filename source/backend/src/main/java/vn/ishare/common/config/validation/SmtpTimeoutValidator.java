package vn.ishare.common.config.validation;

import java.util.List;
import java.util.Properties;
import org.springframework.beans.factory.BeanInitializationException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;

/** Validate actual native JavaMail values too, including direct low-level property overrides. No network I/O. */
@Component
public final class SmtpTimeoutValidator implements BeanPostProcessor {
	private static final List<String> KEYS = List.of(
		"mail.smtp.connectiontimeout", "mail.smtp.timeout", "mail.smtp.writetimeout");

	@Override public Object postProcessBeforeInitialization(Object bean, String beanName) {
		if (bean instanceof JavaMailSenderImpl sender) {
			Properties properties = sender.getJavaMailProperties();
			for (String key : KEYS) {
				if (!positiveInteger(properties.getProperty(key))) {
					// Never echo the supplied value or other mail properties/credentials in diagnostics.
					throw new BeanInitializationException("SMTP " + key + " phải là số nguyên mili-giây dương");
				}
			}
		}
		return bean;
	}

	private static boolean positiveInteger(String value) {
		try {
			return Integer.parseInt(value) > 0;
		} catch (NumberFormatException invalid) {
			return false;
		}
	}
}
