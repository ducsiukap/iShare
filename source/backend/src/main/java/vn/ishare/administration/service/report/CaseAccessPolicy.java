package vn.ishare.administration.service.report;

import org.springframework.stereotype.Component;

import vn.ishare.user.dto.response.UserSummary;
import vn.ishare.user.enums.UserRole;

/**
 * Who may see and take a case (BR-M08-46). Nobody sees a case about themselves; a case about a
 * Moderator is for Admins only. An Admin is never the subject of a case.
 */
@Component
public class CaseAccessPolicy {

	public boolean canSee(UserSummary actor, ReportSubject subject) {
		if (actor.role() != UserRole.MODERATOR && actor.role() != UserRole.ADMIN) return false;
		if (subject.subjectUserId() == actor.userId()) return false;
		if (subject.subjectRole() == UserRole.ADMIN) return false;
		return subject.subjectRole() != UserRole.MODERATOR || actor.role() == UserRole.ADMIN;
	}

	/** Whether {@code actor} may warn or ban {@code target}: no Admin, no self, and only an Admin acts on a Moderator. */
	public boolean canSanction(UserSummary actor, UserSummary target) {
		if (actor.userId() == target.userId()) return false;
		if (target.role() == UserRole.ADMIN) return false;
		if (actor.role() == UserRole.ADMIN) return true;
		return actor.role() == UserRole.MODERATOR && target.role() == UserRole.USER;
	}

	/**
	 * Who may open an account's sanction record: staff only, never their own, never an Admin's, and a Moderator's
	 * only for an Admin. Same limits as the cases about that account (BR-M08-46).
	 */
	public boolean canViewSanctions(UserSummary actor, UserSummary target) {
		if (actor.role() != UserRole.MODERATOR && actor.role() != UserRole.ADMIN) return false;
		if (actor.userId() == target.userId()) return false;
		if (target.role() == UserRole.ADMIN) return false;
		return target.role() != UserRole.MODERATOR || actor.role() == UserRole.ADMIN;
	}
}
