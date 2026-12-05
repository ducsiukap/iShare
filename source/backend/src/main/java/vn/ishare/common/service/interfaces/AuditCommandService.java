package vn.ishare.common.service.interfaces;

import vn.ishare.common.dto.audit.AdminEntry;
import vn.ishare.common.dto.audit.ModerationEntry;

/**
 * Append-only internal audit contract; no HTTP route is supplied.
 * QU-13 currently accepts scalar-only entries: there are no actor/target inputs to silently discard.
 * The resulting records are incomplete audit snapshots until real FK mappings/contracts are restored.
 * Callers own authorization, invocation timing, transaction composition and failure/retry policy.
 * This contract promises no REQUIRES_NEW, mandatory business transaction, after-commit hook,
 * asynchronous invocation or atomic combined admin/moderation command.
 * A save in a caller transaction is not a commit acknowledgement; failures must remain observable.
 */
public interface AuditCommandService {
	void admin(AdminEntry entry);
	void moderation(ModerationEntry entry);
}
