package vn.ishare;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.test.context.TestPropertySource;

/** Verifies opt-in Google registration using dummy credentials and no provider calls. */
@SpringBootTest(properties = {
	"spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
	"APP_ENV_FILE=./src/test/resources/environment-test.env",
	"APP_PROFILES_ACTIVE=test,google-oauth"
})
@TestPropertySource(locations = "classpath:environment-test.env")
class GoogleOAuthConfigurationTests {

	@Autowired
	private ClientRegistrationRepository registrations;

	@Autowired
	private ConfigurableEnvironment environment;

	@Test
	void bindsGoogleCredentialsWhenItsProfileIsEnabled() {
		assertThat(environment.getPropertySources()).noneMatch(source ->
			source.getName().contains("optional:file:./.env"));
		ClientRegistration google = registrations.findByRegistrationId("google");

		assertThat(google).isNotNull();
		assertThat(google.getClientId()).isEqualTo("test-google-client-id");
		assertThat(google.getRedirectUri()).isEqualTo("http://localhost:18081/login/oauth2/code/google");
		assertThat(google.getScopes()).containsExactlyInAnyOrder("openid", "profile", "email");
	}
}
