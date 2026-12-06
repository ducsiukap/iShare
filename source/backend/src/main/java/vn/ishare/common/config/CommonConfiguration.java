package vn.ishare.common.config;

import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.ishare.common.config.properties.CloudinaryProperties;
import vn.ishare.common.config.properties.CorsProperties;
import vn.ishare.common.config.properties.FrontendProperties;
import vn.ishare.common.config.properties.MailSenderProperties;
import vn.ishare.common.config.properties.SmtpTimeoutProperties;
import vn.ishare.common.config.properties.DatabasePoolTimeoutProperties;
import vn.ishare.common.util.time.BusinessTime;

/** Wires common capabilities without contacting a database or external provider. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({FrontendProperties.class, CorsProperties.class,
	MailSenderProperties.class, CloudinaryProperties.class,
	SmtpTimeoutProperties.class, DatabasePoolTimeoutProperties.class})
public class CommonConfiguration {

	@Bean
	@ConditionalOnMissingBean(Clock.class)
	Clock clock() {
		return Clock.systemUTC();
	}

	@Bean
	BusinessTime businessTime(Clock clock) {
		return new BusinessTime(clock);
	}
}
