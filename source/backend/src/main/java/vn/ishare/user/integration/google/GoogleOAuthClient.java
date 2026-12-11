package vn.ishare.user.integration.google;

import java.time.Clock;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.*;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.security.oauth2.client.registration.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import tools.jackson.databind.JsonNode;
import vn.ishare.common.exception.*;

/**
 * Google-only authorization-code client. Provider I/O is called outside
 * business write transactions.
 */
@Component
public class GoogleOAuthClient {
     // Google is an external issuer: tolerate bounded clock drift for iat/nbf; expiry remains strict.
     private static final java.time.Duration CLOCK_SKEW=java.time.Duration.ofSeconds(60);
     private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger(GoogleOAuthClient.class);
     private final ObjectProvider<ClientRegistrationRepository> registrations;
     private final Clock clock;
     private final RestClient http;
     private volatile NimbusJwtDecoder decoder;

     public GoogleOAuthClient(ObjectProvider<ClientRegistrationRepository> registrations, Clock clock) {
          this.registrations = registrations;
          this.clock = clock;
          var factory = new SimpleClientHttpRequestFactory();
          factory.setConnectTimeout(5000);
          factory.setReadTimeout(10000);
          this.http = RestClient.builder().requestFactory(factory).build();
     }

     private ClientRegistration registration() {
          var repo = registrations.getIfAvailable();
          var r = repo == null ? null : repo.findByRegistrationId("google");
          if (r == null)
               throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE);
          URI callback = URI.create(r.getRedirectUri());
          if (callback.getHost() == null || callback.getRawUserInfo() != null || callback.getRawQuery() != null
                    || callback.getRawFragment() != null || !"/login/oauth2/code/google".equals(callback.getPath())
                    || !("https".equals(callback.getScheme()) || "http".equals(callback.getScheme())
                              && java.util.Set.of("localhost", "127.0.0.1", "[::1]").contains(callback.getHost())))
               throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE);
          return r;
     }

     public URI callbackUri() {
          return URI.create(registration().getRedirectUri());
     }

     public URI authorizationUri(OAuthAttemptStore.Attempt attempt) {
          var r = registration();
          return UriComponentsBuilder.fromUriString(r.getProviderDetails().getAuthorizationUri())
                    .queryParam("client_id", r.getClientId()).queryParam("redirect_uri", r.getRedirectUri())
                    .queryParam("response_type", "code").queryParam("scope", "openid email profile")
                    .queryParam("state", attempt.state()).queryParam("nonce", attempt.nonce())
                    .queryParam("code_challenge", OAuthAttemptStore.challenge(attempt.verifier()))
                    .queryParam("code_challenge_method", "S256").build().encode().toUri();
     }

     public GoogleIdentity exchange(String code, OAuthAttemptStore.Attempt attempt) {
          if (code == null || code.isBlank() || code.length() > 4096)
               throw denied();
          var r = registration();
          var form = new LinkedMultiValueMap<String, String>();
          form.add("grant_type", "authorization_code");
          form.add("code", code);
          form.add("client_id", r.getClientId());
          form.add("client_secret", r.getClientSecret());
          form.add("redirect_uri", r.getRedirectUri());
          form.add("code_verifier", attempt.verifier());
          try {
               var body = http.post().uri(r.getProviderDetails().getTokenUri())
                         .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(JsonNode.class);
               if (body == null || !body.has("id_token") || !body.get("id_token").isString())
                    throw denied();
               return verify(body.get("id_token").asText(), attempt);
          } catch (BusinessException safe) {
               throw safe;
          } catch (RuntimeException providerFailure) {
               LOG.warn("Google OAuth token exchange failed: category={}, status={}",providerFailure.getClass().getSimpleName(),providerFailure instanceof RestClientResponseException response?response.getStatusCode().value():0);
               throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE);
          }
     }

     public GoogleIdentity verify(String raw, OAuthAttemptStore.Attempt attempt) {
          var r = registration();
          try {
               var jwt = decoder(r).decode(raw);
               if (!Boolean.TRUE.equals(jwt.getClaims().get("email_verified"))
                         || !(jwt.getClaims().get("nonce") instanceof String nonce)
                         || !MessageDigest.isEqual(nonce.getBytes(StandardCharsets.UTF_8),
                                   attempt.nonce().getBytes(StandardCharsets.UTF_8)))
                    throw denied();
               Object emailClaim = jwt.getClaims().get("email");
               if (!(emailClaim instanceof String email) || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))
                    throw denied();
               String canonical = email.strip().toLowerCase(java.util.Locale.ROOT);
               Object hd = jwt.getClaims().get("hd");
               return new GoogleIdentity(jwt.getSubject(), canonical,
                         canonical.endsWith("@gmail.com") || hd instanceof String domain && !domain.isBlank());
          } catch (BusinessException safe) {
               throw safe;
          } catch (RuntimeException invalid) {
               LOG.warn("Google OAuth identity validation failed: category={}",invalid.getClass().getSimpleName());
               throw denied();
          }
     }

     private NimbusJwtDecoder decoder(ClientRegistration r) {
          var current = decoder;
          if (current != null)
               return current;
          synchronized (this) {
               if (decoder == null) {
                    var d = NimbusJwtDecoder.withJwkSetUri(r.getProviderDetails().getJwkSetUri())
                              .jwsAlgorithm(SignatureAlgorithm.RS256).build();
                    d.setJwtValidator(jwt -> {
                         try {
                              var now = clock.instant();
                              var latestAllowed = now.plus(CLOCK_SKEW);
                              var issuer = jwt.getClaimAsString("iss");
                              var audience = jwt.getAudience();
                              Object azp = jwt.getClaims().get("azp");
                              boolean ok = java.util.Set.of("https://accounts.google.com", "accounts.google.com")
                                        .contains(issuer) && audience.contains(r.getClientId())
                                        && (azp == null ? audience.size() == 1 : r.getClientId().equals(azp))
                                        && jwt.getExpiresAt() != null && now.isBefore(jwt.getExpiresAt())
                                        && jwt.getIssuedAt() != null && !jwt.getIssuedAt().isAfter(latestAllowed)
                                        && (jwt.getNotBefore() == null || !jwt.getNotBefore().isAfter(latestAllowed));
                              if(!ok) LOG.warn("Google OAuth claim validation rejected: issuer={}, audience={}, expiry={}, issuedAt={}, notBefore={}",
                                   java.util.Set.of("https://accounts.google.com","accounts.google.com").contains(issuer),
                                   audience.contains(r.getClientId()),jwt.getExpiresAt()!=null && now.isBefore(jwt.getExpiresAt()),
                                   jwt.getIssuedAt()!=null && !jwt.getIssuedAt().isAfter(latestAllowed),jwt.getNotBefore()==null || !jwt.getNotBefore().isAfter(latestAllowed));
                              return ok ? OAuth2TokenValidatorResult.success() : invalid();
                         } catch (RuntimeException malformed) {
                              return invalid();
                         }
                    });
                    decoder = d;
               }
               return decoder;
          }
     }

     private static OAuth2TokenValidatorResult invalid() {
          return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Invalid Google identity", null));
     }

     private static BusinessException denied() {
          return new BusinessException(CommonErrorCode.UNAUTHENTICATED);
     }
}
