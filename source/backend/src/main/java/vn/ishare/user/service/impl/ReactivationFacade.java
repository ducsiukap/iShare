package vn.ishare.user.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.user.dto.internal.*;
import vn.ishare.user.dto.request.ReactivateRequest;
import vn.ishare.user.dto.response.CodeRequestView;
import vn.ishare.user.service.interfaces.*;
import vn.ishare.common.service.interfaces.AuthenticatedStreamService;

@Service
@Transactional(propagation = Propagation.NEVER)
public class ReactivationFacade {
     private final ReactivationService service;
     private final AuthMailService mail;
     private final AuthenticatedStreamService streams;

     public ReactivationFacade(ReactivationService service, AuthMailService mail, AuthenticatedStreamService streams) {
          this.service = service;
          this.mail = mail;
          this.streams = streams;
     }

     public CodeRequestView requestCode(String email) {
          var prepared = service.prepareCode(email);
          if (prepared instanceof PreparedCode.Send send)
               try {
                    mail.sendReactivation(send.email(), send.rawCode());
               } catch (RuntimeException failure) {
                    org.slf4j.LoggerFactory.getLogger(getClass()).warn("Reactivation mail unconfirmed");
               }
          return new CodeRequestView("CHECK_EMAIL", prepared.requestNow().plusSeconds(60), prepared.requestNow());
     }

     public ReactivationOutcome confirm(ReactivateRequest input) {
          var result = service.confirm(input);
          if (result instanceof ReactivationOutcome.Active active)
               for (long sid : active.oldSids())
                    try {
                         streams.closeSession(active.userId(), sid);
                    } catch (RuntimeException failure) {
                         org.slf4j.LoggerFactory.getLogger(getClass()).warn("Reactivation stream cleanup unconfirmed");
                    }
          return result;
     }
}
