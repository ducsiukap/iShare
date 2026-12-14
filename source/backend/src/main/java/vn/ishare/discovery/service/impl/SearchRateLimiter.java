package vn.ishare.discovery.service.impl;
import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.common.service.interfaces.RateLimiter;
import vn.ishare.common.ratelimit.RateLimitRule;
import vn.ishare.common.exception.*;
/** Discovery budgets share the common exact sliding-window implementation. */
@Component
public class SearchRateLimiter {
 public enum RateBucket { SUGGEST, SUBMIT }
 public record RatePermit(boolean allowed,long retryAfterSeconds) {}
 private final RateLimiter limiter;
 public SearchRateLimiter(RateLimiter limiter){this.limiter=limiter;}
 public RatePermit acquire(@Nullable Long userId,String clientIp,RateBucket bucket) {
  java.util.Objects.requireNonNull(bucket);
  if(userId!=null && userId<=0)throw new IllegalArgumentException("Positive viewer required");
  if(userId==null && (clientIp==null || clientIp.isBlank()))throw new IllegalArgumentException("Client address required");
  int cap=bucket==RateBucket.SUGGEST ? (userId==null?30:45) : (userId==null?10:20);
  String key="discovery:"+bucket+":"+(userId==null?"ip:"+clientIp:"user:"+userId);
  try { limiter.check(key,new RateLimitRule(cap,Duration.ofSeconds(60))); return new RatePermit(true,0); }
  catch(BusinessException ex) {
   if(ex.errorCode()!=CommonErrorCode.RATE_LIMITED)throw ex;
   return new RatePermit(false,((Number)ex.details().get("retryAfterSeconds")).longValue());
  }
 }
}
