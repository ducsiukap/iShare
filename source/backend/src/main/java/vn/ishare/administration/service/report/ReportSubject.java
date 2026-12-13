package vn.ishare.administration.service.report;

import vn.ishare.administration.enums.ReportTargetType;
import vn.ishare.user.enums.UserRole;

/** Who a case is about: for an account, the account itself. */
public record ReportSubject(ReportTargetType targetType, long targetId, long subjectUserId, UserRole subjectRole) { }
