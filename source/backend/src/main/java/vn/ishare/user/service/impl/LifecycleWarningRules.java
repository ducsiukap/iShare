package vn.ishare.user.service.impl;

import java.time.*;

public final class LifecycleWarningRules {
     private LifecycleWarningRules() {
     }

     public static boolean due(Instant cycle, Instant now) {
          return cycle != null && !now.isBefore(cycle.plus(Duration.ofDays(13)))
                    && now.isBefore(cycle.plus(Duration.ofDays(14)));
     }
}
