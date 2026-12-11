package vn.ishare.workflow.controller;

import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import tools.jackson.databind.ObjectMapper;
import vn.ishare.user.integration.google.*;
import vn.ishare.user.dto.request.GoogleSignupRequest;
import vn.ishare.user.dto.response.*;
import vn.ishare.user.security.TokenHasher;
import vn.ishare.workflow.service.interfaces.*;
import vn.ishare.common.config.properties.FrontendProperties;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.exception.*;

@RestController
public class GoogleOAuthController {
     private static final String COOKIE = "ishare.oauth";
     private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger(GoogleOAuthController.class);
     private final OAuthAttemptStore attempts;
     private final GoogleOAuthClient google;
     private final AccountWorkflowService workflow;
     private final GoogleSignupService signup;
     private final TokenHasher tokens;
     private final ObjectMapper mapper;
     private final String frontendOrigin;

     public GoogleOAuthController(OAuthAttemptStore attempts, GoogleOAuthClient google, AccountWorkflowService workflow,
               GoogleSignupService signup, TokenHasher tokens, ObjectMapper mapper, FrontendProperties frontend) {
          this.attempts = attempts;
          this.google = google;
          this.workflow = workflow;
          this.signup = signup;
          this.tokens = tokens;
          this.mapper = mapper;
          URI uri = frontend.baseUrl();
          if (uri.getHost() == null || uri.getRawUserInfo() != null || uri.getRawQuery() != null
                    || uri.getRawFragment() != null
                    || !("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))
                    || !(uri.getRawPath() == null || uri.getRawPath().isEmpty() || uri.getRawPath().equals("/")))
               throw new IllegalArgumentException("Invalid frontend origin");
          this.frontendOrigin = uri.getScheme() + "://" + uri.getRawAuthority();
     }

     @GetMapping("/oauth2/authorization/google")
     public ResponseEntity<Void> start(HttpServletRequest request, @RequestParam String requestId,
               @RequestParam String challenge) {
          if (!requestId.matches("[A-Za-z0-9_-]{8,128}") || !challenge.matches("[A-Za-z0-9_-]{43}")
                    || request.getParameterMap().size() != 2 || request.getParameterValues("requestId").length != 1
                    || request.getParameterValues("challenge").length != 1)
               throw new BusinessException(CommonErrorCode.BAD_REQUEST);
          URI callback = google.callbackUri();
          String binding = tokens.newOpaqueToken();
          String device = Optional.ofNullable(request.getHeader("User-Agent")).orElse("Google browser");
          if (device.length() > 1000)
               device = device.substring(0, 1000);
          var attempt = attempts.create(requestId, binding, challenge, device);
          URI target = google.authorizationUri(attempt);
          var stateCookie = ResponseCookie.from(cookieName(attempt.state()), binding).httpOnly(true)
                    .secure("https".equals(callback.getScheme())).sameSite("Lax").path("/")
                    .maxAge(java.time.Duration.ofMinutes(5)).build();
          return ResponseEntity.status(HttpStatus.FOUND).cacheControl(CacheControl.noStore())
                    .header(HttpHeaders.SET_COOKIE, stateCookie.toString()).location(target).build();
     }

     @GetMapping("/login/oauth2/code/google")
     public ResponseEntity<String> callback(HttpServletRequest request, @RequestParam String state) {
          if (!state.matches("[A-Za-z0-9_-]{43}") || request.getParameterValues("state").length != 1)
               throw new BusinessException(CommonErrorCode.BAD_REQUEST);
          var attempt = attempts.consume(state, cookie(request, state));
          OAuthOutcome outcome;
          String code = request.getParameter("code"), error = request.getParameter("error");
          if (error != null || code == null || request.getParameterValues("code").length != 1)
               outcome = new OAuthOutcome.Failure(attempt.requestId(), 400, null);
          else
               try {
                    outcome = workflow.completeGoogle(google.exchange(code, attempt), attempt);
               } catch (BusinessException denied) {
                    LOG.warn("Google OAuth callback rejected: status={}",denied.errorCode().status().value());
                    outcome = new OAuthOutcome.Failure(attempt.requestId(), denied.errorCode().status().value(),
                              safeFailure(denied.details()));
               } catch (org.springframework.dao.DataIntegrityViolationException conflict) {
                    LOG.warn("Google OAuth callback failed: category=database-conflict");
                    outcome = new OAuthOutcome.Failure(attempt.requestId(), 409, null);
               } catch (RuntimeException failure) {
                    LOG.warn("Google OAuth callback failed: category={}",failure.getClass().getSimpleName());
                    outcome = new OAuthOutcome.Failure(attempt.requestId(), 500, null);
               }
          LOG.info("Google OAuth callback outcome={}",outcome instanceof OAuthOutcome.Authenticated?"AUTHENTICATED":outcome instanceof OAuthOutcome.SignupRequired?"SIGNUP_REQUIRED":"FAILED");
          return html(outcome, state);
     }

     @PostMapping("/api/v1/auth/register/google")
     public ResponseEntity<ApiResponse<AuthView>> register(@Valid @RequestBody GoogleSignupRequest request,
               @RequestHeader(name = "X-OAuth-Proof", required = false) String browserProof) {
          AuthView auth;
          try {
               auth = signup.register(request, browserProof);
          } catch (BusinessException safe) {
               throw safe;
          } catch (org.springframework.dao.DataIntegrityViolationException conflict) {
               throw new BusinessException(CommonErrorCode.CONFLICT);
          } catch (RuntimeException failure) {
               throw new BusinessException(CommonErrorCode.INTERNAL_ERROR);
          }
          return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .body(new ApiResponse<>(200, "Đăng ký Google thành công", auth));
     }

     private String cookieName(String state) {
          return ("https".equals(google.callbackUri().getScheme()) ? "__Host-" : "") + COOKIE + "." + state;
     }

     private String cookie(HttpServletRequest request, String state) {
          if (request.getCookies() == null)
               return null;
          String found = null;
          for (var cookie : request.getCookies())
               if (cookieName(state).equals(cookie.getName())) {
                    if (found != null || !cookie.getValue().matches("[A-Za-z0-9_-]{43}"))
                         return null;
                    found = cookie.getValue();
               }
          return found;
     }

     private Map<String, Object> safeFailure(Map<String, Object> details) {
          var safe = new LinkedHashMap<String, Object>();
          if (Boolean.TRUE.equals(details.get("maintenance")))
               safe.put("maintenance", true);
          if ("DEACTIVATED".equals(details.get("accountStatus")))
               safe.put("accountStatus", "DEACTIVATED");
          if (java.util.Set.of("EMAIL", "GOOGLE").contains(String.valueOf(details.get("authenticationMethod"))))
               safe.put("authenticationMethod", details.get("authenticationMethod"));
          return safe.isEmpty() ? null : Map.copyOf(safe);
     }

     private ResponseEntity<String> html(OAuthOutcome outcome, String state) {
          String nonce = tokens.newOpaqueToken();
          String payload = escape(mapper.writeValueAsString(outcome)),
                    target = escape(mapper.writeValueAsString(frontendOrigin));
          String body = "<!doctype html><html lang=\"vi\"><meta charset=\"utf-8\"><title>iShare</title><body><script nonce=\""
                    + nonce + "\">const payload=" + payload + ";window.opener?.postMessage(payload," + target
                    + ");window.close();</script>Hoàn tất xác thực. Bạn có thể đóng cửa sổ này.</body></html>";
          return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).cacheControl(CacheControl.noStore())
                    .header(HttpHeaders.SET_COOKIE,
                              ResponseCookie.from(cookieName(state), "").httpOnly(true)
                                        .secure("https".equals(google.callbackUri().getScheme())).sameSite("Lax")
                                        .path("/").maxAge(java.time.Duration.ZERO).build().toString())
                    .header("Referrer-Policy", "no-referrer")
                    .header("Content-Security-Policy", "default-src 'none'; script-src 'nonce-" + nonce
                              + "'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'")
                    .body(body);
     }

     private static String escape(String json) {
          return json.replace("<", "\\u003c").replace(">", "\\u003e").replace("&", "\\u0026")
                    .replace(String.valueOf((char) 0x2028), "\\u2028")
                    .replace(String.valueOf((char) 0x2029), "\\u2029");
     }
}
