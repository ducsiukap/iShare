package vn.ishare.user.security;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Collections;
import org.springframework.stereotype.Component;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import tools.jackson.databind.JsonNode;
import vn.ishare.common.config.JwtConfiguration;
import vn.ishare.common.exception.*;
import vn.ishare.user.dto.internal.VerifiedLogoutProof;
import vn.ishare.user.repository.LoginSessionRepository;

/**
 * Exact-one-proof transport. No generic account gate: valid absent JWT sessions
 * are idempotent.
 */
@Component
public class LogoutProofResolver {
     private final JwtDecoder decoder;
     private final LoginSessionRepository sessions;
     private final TokenHasher hasher;

     public LogoutProofResolver(JwtDecoder decoder, LoginSessionRepository sessions, TokenHasher hasher) {
          this.decoder = decoder;
          this.sessions = sessions;
          this.hasher = hasher;
     }

     public VerifiedLogoutProof resolve(HttpServletRequest request, JsonNode body) {
          if (request.getQueryString() != null)
               throw new BusinessException(CommonErrorCode.BAD_REQUEST);
          var headers = Collections.list(request.getHeaders("Authorization"));
          if (headers.size() > 1 || !headers.isEmpty() && body != null)
               throw new BusinessException(CommonErrorCode.BAD_REQUEST);
          if (!headers.isEmpty()) {
               String header = headers.getFirst();
               if (!header.matches("(?i:Bearer) [A-Za-z0-9_.-]+"))
                    throw unauthorized();
               try {
                    var jwt = decoder.decode(header.substring(7));
                    return new VerifiedLogoutProof.Jwt(JwtConfiguration.positiveId(jwt.getSubject()),
                              JwtConfiguration.positiveId(String.valueOf(jwt.getClaims().get("sid"))),
                              java.util.Objects.requireNonNull(jwt.getExpiresAt()));
               } catch (RuntimeException invalid) {
                    throw unauthorized();
               }
          }
          if (body == null)
               throw unauthorized();
          if (!body.isObject() || body.size() != 1 || !body.has("refreshToken") || !body.get("refreshToken").isString())
               throw new BusinessException(CommonErrorCode.BAD_REQUEST);
          String raw = body.get("refreshToken").asText();
          if (!raw.matches("[A-Za-z0-9_-]{43}"))
               throw unauthorized();
          String hash = hasher.hash(raw);
          var locator = sessions.locateByRefreshHash(hash).orElseThrow(LogoutProofResolver::unauthorized);
          var row = sessions.findById(locator.sid()).orElseThrow(LogoutProofResolver::unauthorized);
          return new VerifiedLogoutProof.Refresh(locator.userId(), locator.sid(), hash, row.getRefreshExpiresAt());
     }

     private static BusinessException unauthorized() {
          return new BusinessException(CommonErrorCode.UNAUTHENTICATED);
     }
}
