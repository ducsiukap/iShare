package vn.ishare.user.service.impl;

import java.util.Optional;
import org.springframework.stereotype.Service;
import vn.ishare.common.security.*;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.common.exception.*;
import vn.ishare.user.dto.response.ViewerContext;
import vn.ishare.user.service.interfaces.*;

@Service
public class ViewerAccessServiceImpl implements ViewerAccessService {
     private final AccountGate gate;
     private final SessionService sessions;
     private final FeatureSwitchService switches;

     public ViewerAccessServiceImpl(AccountGate gate, SessionService sessions, FeatureSwitchService switches) {
          this.gate = gate;
          this.sessions = sessions;
          this.switches = switches;
     }

     public ViewerContext resolveViewer(Optional<CurrentUser> actor) {
          if (actor.isEmpty()) {
               if (switches.isOn(ConfigSwitchName.MAINTENANCE_MODE))
                    throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE);
               return new ViewerContext(null, null, null);
          }
          var decision = gate.check(actor.get(), RequestOperation.APP);
          if (!decision.allowed()) {
               var error = new BusinessException(decision.status() == 401 ? CommonErrorCode.UNAUTHENTICATED
                         : decision.status() == 503 ? CommonErrorCode.SERVICE_UNAVAILABLE
                                   : CommonErrorCode.ACCESS_DENIED);
               for (var entry : decision.data().entrySet())
                    error = error.with(entry.getKey(), entry.getValue());
               throw error;
          }
          var snapshot = sessions.snapshot(actor.get());
          if (snapshot.access().destination() != vn.ishare.user.enums.Destination.APP)
               throw new BusinessException(CommonErrorCode.ACCESS_DENIED).with("access", snapshot.access());
          return new ViewerContext(snapshot.user().id(), snapshot.user().role(), snapshot.access());
     }
}
