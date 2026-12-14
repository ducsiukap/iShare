package vn.ishare.common.config;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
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
import vn.ishare.common.security.AccountGate;
import vn.ishare.common.security.RequestGateFilter;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;

/**
 * Stateless Bearer API with DB-backed authority. OAuth navigation is added separately by T09.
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
		configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-OAuth-Proof"));
		configuration.setExposedHeaders(List.of("Retry-After"));
		configuration.setAllowCredentials(false);
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", configuration);
		return source;
	}

	@Bean
	SecurityFilterChain apiSecurity(HttpSecurity http, CorsConfigurationSource corsConfigurationSource,
			ApiResponseWriter writer, JsonAuthenticationEntryPoint entryPoint, JsonAccessDeniedHandler denied,
            JwtDecoder decoder, AccountGate gate)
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
        var bearer=new DefaultBearerTokenResolver();
		return http
				.cors(AbstractHttpConfigurer::disable)
				.addFilterBefore(corsFilter, CorsFilter.class)
				.httpBasic(AbstractHttpConfigurer::disable)
				.formLogin(AbstractHttpConfigurer::disable)
				.logout(AbstractHttpConfigurer::disable)
				.requestCache(AbstractHttpConfigurer::disable)
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // API accepts no ambient auth cookies. Non-API paths retain CSRF protection.
				.csrf(csrf -> csrf.ignoringRequestMatchers(ApiPaths.V1+"/**"))
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.decoder(decoder))
                    .authenticationEntryPoint(entryPoint).accessDeniedHandler(denied)
                    .bearerTokenResolver(request -> {
                        String path=request.getRequestURI().substring(request.getContextPath().length());
                        if (request.getMethod().equals("POST") && (path.equals(ApiPaths.V1+"/auth/refresh")
                                    || path.equals(ApiPaths.V1+"/auth/register/google") || path.equals(ApiPaths.V1+"/auth/logout") || path.equals(ApiPaths.V1+"/auth/login") || path.equals(ApiPaths.V1+"/auth/register") || path.equals(ApiPaths.V1+"/auth/verify-email") || path.equals(ApiPaths.V1+"/auth/password/forgot") || path.equals(ApiPaths.V1+"/auth/password/reset") || path.equals(ApiPaths.V1+"/auth/reactivate/request") || path.equals(ApiPaths.V1+"/auth/reactivate"))
                                || request.getMethod().equals("GET") && (path.equals(ApiPaths.V1+"/config/public")
                                    || path.equals(ApiPaths.V1+"/policy/current") || path.equals("/oauth2/authorization/google") || path.equals("/login/oauth2/code/google"))) return null;
                        return bearer.resolve(request);
                    }))
                .addFilterAfter(new RequestGateFilter(gate,writer),BearerTokenAuthenticationFilter.class)
				.exceptionHandling(
						errors -> errors.authenticationEntryPoint(entryPoint).accessDeniedHandler(denied))
				.authorizeHttpRequests(requests -> requests
						.requestMatchers(HttpMethod.GET, ApiPaths.V1 + "/feed", ApiPaths.V1 + "/feed/new-count",
							ApiPaths.V1 + "/trending/posts", ApiPaths.V1 + "/trending/topics", ApiPaths.V1 + "/trending/tags",
							ApiPaths.V1 + "/search/posts", ApiPaths.V1 + "/search/suggest").permitAll()
						.requestMatchers(HttpMethod.GET, ApiPaths.V1 + "/config/public", ApiPaths.V1 + "/users/by-username/*",
								ApiPaths.V1 + "/users/*/posts", ApiPaths.V1 + "/posts/*", ApiPaths.V1 + "/posts/*/revisions", ApiPaths.V1 + "/posts/*/comments", ApiPaths.V1 + "/groups", ApiPaths.V1 + "/groups/*", ApiPaths.V1 + "/groups/*/members", ApiPaths.V1 + "/group-invites/*").permitAll()
                        .requestMatchers(HttpMethod.GET,ApiPaths.V1+"/policy/current","/oauth2/authorization/google","/login/oauth2/code/google").permitAll()
                        .requestMatchers(HttpMethod.POST,ApiPaths.V1+"/auth/refresh",ApiPaths.V1+"/auth/login",ApiPaths.V1+"/auth/logout").permitAll()
                        .requestMatchers(HttpMethod.POST,ApiPaths.V1+"/auth/reactivate/request",ApiPaths.V1+"/auth/reactivate").permitAll()
                        .requestMatchers(HttpMethod.POST,ApiPaths.V1+"/auth/password/forgot",ApiPaths.V1+"/auth/password/reset").permitAll()
                        .requestMatchers(HttpMethod.POST,ApiPaths.V1+"/auth/register",ApiPaths.V1+"/auth/verify-email",ApiPaths.V1+"/auth/register/google").permitAll()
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
