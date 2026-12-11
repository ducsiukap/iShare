package vn.ishare.user.service.impl;
import java.time.*;
public final class PurgeRules {private PurgeRules(){}public static boolean due(Instant cycle,Instant now){return cycle!=null && !now.isBefore(cycle.plus(Duration.ofDays(14)));}}
