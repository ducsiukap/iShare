package vn.ishare.common.config.properties;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** Validate the same native keys bound by Boot to Hikari; this bean opens no database connection. */
@Validated
@ConfigurationProperties("spring.datasource.hikari")
public record DatabasePoolTimeoutProperties(
	@DefaultValue("30000") @Min(250) long connectionTimeout,
	@DefaultValue("5000") @Min(250) long validationTimeout) {

	@AssertTrue(message = "Thời gian kiểm tra kết nối DB phải ngắn hơn thời gian chờ lấy kết nối từ pool")
	public boolean isValidationTimeoutWithinConnectionWait() {
		return validationTimeout < connectionTimeout;
	}
}
