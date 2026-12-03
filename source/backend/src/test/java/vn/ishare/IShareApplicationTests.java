package vn.ishare;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

// Load fake test credentials, never the developer's private .env or live services.
@SpringBootTest(properties = {
	"spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
	"APP_ENV_FILE=./src/test/resources/environment-test.env",
	"APP_PROFILES_ACTIVE=test"
})
@TestPropertySource(locations = "classpath:environment-test.env")
@AutoConfigureMockMvc
class IShareApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ConfigurableEnvironment environment;

	@Autowired
	private ApplicationContext applicationContext;

	@Test
	void contextLoads() {
	}

	@Test
	void resolvesEnvironmentFileValuesAndTypedDefaults() {
		assertThat(environment.getPropertySources()).anyMatch(source ->
			source.getName().startsWith("Config resource ")
				&& source.getName().contains("environment-test.env"));
		assertThat(environment.getPropertySources()).noneMatch(source ->
			source.getName().contains("optional:file:./.env"));
		assertThat(environment.getProperty("spring.application.name")).isEqualTo("ishare-config-test");
		assertThat(environment.getProperty("server.port", Integer.class)).isEqualTo(18081);
		assertThat(environment.getProperty("spring.datasource.url"))
			.isEqualTo("jdbc:postgresql://test-db:15432/ishare_test");
		assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("update");
		assertThat(environment.getProperty("spring.rabbitmq.password")).isEqualTo("test-rabbit-password");
		assertThat(environment.getProperty("spring.mail.password")).isEqualTo("test-mail-password");
		assertThat(environment.getProperty("app.security.jwt.secret"))
			.isEqualTo("MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=");
		assertThat(environment.getProperty("app.integrations.openai.api-key")).isEqualTo("test-only-ai-key");
		assertThat(environment.getProperty("app.outbox.poll-interval")).isEqualTo("1s");
		assertThat(environment.getProperty("app.messaging.consumer-retry.max-retries", Integer.class))
			.isEqualTo(3);
		assertThat(environment.getProperty("springdoc.api-docs.enabled", Boolean.class)).isTrue();
	}

	@Test
	void leavesGoogleRegistrationDisabledWithoutItsProfile() {
		assertThat(applicationContext.getBeansOfType(ClientRegistrationRepository.class)).isEmpty();
	}

	@Test
	@WithMockUser
	void exposesOpenApiDefinitionToAuthenticatedUsers() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.openapi", startsWith("3.")))
			.andExpect(jsonPath("$.paths").isMap());
	}

	@Test
	@WithMockUser
	void servesSwaggerUiToAuthenticatedUsers() throws Exception {
		mockMvc.perform(get("/swagger-ui/index.html"))
			.andExpect(status().isOk())
			.andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML));
	}

	@Test
	void keepsApiDocumentationProtectedByDefaultSecurity() throws Exception {
		mockMvc.perform(get("/v3/api-docs").accept(MediaType.APPLICATION_JSON))
			.andExpect(status().isUnauthorized());
	}

}
