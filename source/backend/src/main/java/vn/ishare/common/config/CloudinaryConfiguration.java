package vn.ishare.common.config;

import com.cloudinary.Cloudinary;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.ishare.common.config.properties.CloudinaryProperties;
import vn.ishare.common.integration.storage.CloudinaryFileStorage;
import vn.ishare.common.service.interfaces.FileStorage;

/** Explicit credentials avoid Cloudinary's implicit CLOUDINARY_URL environment lookup. */
@Configuration(proxyBeanMethods = false)
public class CloudinaryConfiguration {
	@Bean
	FileStorage fileStorage(CloudinaryProperties properties) {
		Cloudinary client = properties.isConfigured() ? new Cloudinary(Map.of(
			"cloud_name", properties.cloudName(), "api_key", properties.apiKey(),
			"api_secret", properties.apiSecret(), "secure", true,
			// cloudinary-http5 2.6.0 applies this seconds value to connect, pool-lease and response waits.
			"timeout", properties.timeoutSeconds())) : null;
		return new CloudinaryFileStorage(client, properties.folder());
	}
}
