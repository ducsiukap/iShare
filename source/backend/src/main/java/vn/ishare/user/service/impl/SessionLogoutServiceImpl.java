package vn.ishare.user.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.user.dto.internal.*;
import vn.ishare.user.service.interfaces.*;
import vn.ishare.common.service.interfaces.AuthenticatedStreamService;

/**
 * Socket cleanup runs only after the transactional proxy has committed the
 * session delete.
 */
@Service
public class SessionLogoutServiceImpl implements SessionLogoutService {
     private final SessionService sessions;
     private final AuthenticatedStreamService streams;
     private final io.micrometer.core.instrument.Counter failures;

     public SessionLogoutServiceImpl(SessionService sessions, AuthenticatedStreamService streams,
               io.micrometer.core.instrument.MeterRegistry meters) {
          this.sessions = sessions;
          this.streams = streams;
          this.failures = meters.counter("ishare.sse.session.cleanup.failures");
     }

     @Override
     @Transactional(propagation = Propagation.NEVER)
     public RevokedSession logout(VerifiedLogoutProof proof) {
          var revoked = sessions.revokeCurrent(proof);
          try {
               streams.closeSession(revoked.userId(), revoked.sid());
          } catch (RuntimeException failure) {
               failures.increment();
               org.slf4j.LoggerFactory.getLogger(getClass()).warn("Session stream cleanup unconfirmed");
          }
          return revoked;
     }
}
