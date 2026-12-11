package vn.ishare.common.service.impl;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import vn.ishare.common.security.*;
import vn.ishare.common.exception.*;
import vn.ishare.common.service.interfaces.AuthenticatedStreamService;
import vn.ishare.common.web.sse.SseConnectionRegistry;
@Service
public class AuthenticatedStreamServiceImpl implements AuthenticatedStreamService {
 private final AccountGate gate;private final SseConnectionRegistry registry;
 private final java.util.concurrent.ConcurrentMap<SessionStreamAccess.Key,Integer> pending=new java.util.concurrent.ConcurrentHashMap<>();
 public AuthenticatedStreamServiceImpl(AccountGate gate,SseConnectionRegistry registry){this.gate=gate;this.registry=registry;}
 @Override public SseEmitter open(CurrentUser actor){
  var decision=gate.check(actor,RequestOperation.APP);
  if(!decision.allowed())throw new BusinessException(decision.status()==401?CommonErrorCode.UNAUTHENTICATED:decision.status()==503?CommonErrorCode.SERVICE_UNAVAILABLE:CommonErrorCode.ACCESS_DENIED);
  var connection=registry.open(actor.userId(),actor.sid());
  if(!registry.authorized(connection)){registry.close(connection);throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);}
  return connection.emitter();
 }
 @Override public void closeSession(long userId,long sid){
  var key=new SessionStreamAccess.Key(userId,sid);pending.putIfAbsent(key,0);
  registry.closeSession(userId,sid);pending.remove(key);
 }
 @Scheduled(fixedDelay=5000) public void retryCleanup(){
  pending.forEach((key,attempt)->{try{registry.closeSession(key.userId(),key.sid());pending.remove(key);}catch(RuntimeException failure){if(attempt>=2)pending.remove(key);else pending.replace(key,attempt,attempt+1);}});
 }
}
