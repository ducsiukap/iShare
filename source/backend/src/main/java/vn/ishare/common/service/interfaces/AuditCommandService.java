package vn.ishare.common.service.interfaces;

import vn.ishare.common.dto.audit.AdminEntry;
import vn.ishare.common.dto.audit.ModerationEntry;

/**
 * Append-only internal audit contract; no HTTP route is supplied.
 * Optional actor/target IDs are stored as references; callers supply trusted, authorized context.
 * Missing IDs remain null for historical or reference-free records.
 * Callers own authorization, invocation timing, transaction composition and failure/retry policy.
 * This contract promises no REQUIRES_NEW, mandatory business transaction, after-commit hook,
 * asynchronous invocation or atomic combined admin/moderation command.
 * A save in a caller transaction is not a commit acknowledgement; failures must remain observable.
 */
public interface AuditCommandService {
	void admin(AdminEntry entry);
	void moderation(ModerationEntry entry);
}
