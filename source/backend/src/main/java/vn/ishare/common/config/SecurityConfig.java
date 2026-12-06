package vn.ishare.common.config;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.DefaultCorsProcessor;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;
import vn.ishare.common.web.ApiResponseWriter;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.common.security.JsonAccessDeniedHandler;
import vn.ishare.common.security.JsonAuthenticationEntryPoint;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.config.properties.CorsProperties;

/**
 * Bootstrap boundary only: no JWT decoder, login mechanism or account/session
 * bypass.
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

	@Bean
	CorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
		List<String> origins = properties.allowedOrigins();
		if (origins.isEmpty())
			throw invalidOrigins();
		for (String origin : origins) {
			URI uri;
			try {
				uri = URI.create(origin);
			} catch (IllegalArgumentException error) {
				throw invalidOrigins();
			}
			if (origin.contains("*") || !("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
					|| uri.getHost() == null || uri.getRawUserInfo() != null || uri.getRawQuery() != null
					|| uri.getRawFragment() != null || (uri.getRawPath() != null && !uri.getRawPath().isEmpty())) {
				throw invalidOrigins();
			}
		}
		CorsConfiguration configuration = new CorsConfiguration();
		configuration.setAllowedOrigins(origins);
		configuration.setAllowedMethods(List.of("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
		configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
		configuration.setExposedHeaders(List.of("Retry-After"));
		configuration.setAllowCredentials(false);
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", configuration);
		return source;
	}

	@Bean
	SecurityFilterChain apiSecurity(HttpSecurity http, CorsConfigurationSource corsConfigurationSource,
			ApiResponseWriter writer, JsonAuthenticationEntryPoint entryPoint, JsonAccessDeniedHandler denied)
			throws Exception {
		// Keep this filter inside Security only, avoiding duplicate servlet filter
		// registration.
		CorsFilter corsFilter = new CorsFilter(corsConfigurationSource);
		corsFilter.setCorsProcessor(new DefaultCorsProcessor() {
			@Override
			protected void rejectRequest(ServerHttpResponse response) throws IOException {
				writer.write(response, CommonErrorCode.ACCESS_DENIED, null);
			}
		});
		return http
				.cors(AbstractHttpConfigurer::disable)
				.addFilterBefore(corsFilter, CorsFilter.class)
				.httpBasic(AbstractHttpConfigurer::disable)
				.formLogin(AbstractHttpConfigurer::disable)
				.logout(AbstractHttpConfigurer::disable)
				.requestCache(AbstractHttpConfigurer::disable)
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				// CsrfConfigurer reuses the accessDeniedHandler from exceptionHandling below.
				.csrf(Customizer.withDefaults())
				.exceptionHandling(
						errors -> errors.authenticationEntryPoint(entryPoint).accessDeniedHandler(denied))
				.authorizeHttpRequests(requests -> requests
						.requestMatchers(HttpMethod.GET, ApiPaths.V1 + "/config/public").permitAll()
						.requestMatchers(ApiPaths.ADMIN + "/**").hasRole("ADMIN")
						.requestMatchers(ApiPaths.MOD + "/**").hasAnyRole("MODERATOR", "ADMIN")
						.anyRequest().authenticated())
				.build();
	}

	private IllegalArgumentException invalidOrigins() {
		return new IllegalArgumentException(
				"app.cors.allowed-origins requires explicit HTTP(S) origins without paths or wildcards");
	}
}
