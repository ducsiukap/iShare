package vn.ishare.common.service.interfaces;

import java.util.Optional;
import vn.ishare.common.dto.audit.AdminLogQuery;
import vn.ishare.common.dto.audit.AdminLogView;
import vn.ishare.common.dto.audit.ModerationLogQuery;
import vn.ishare.common.dto.audit.ModerationLogView;
import vn.ishare.common.dto.response.PageResponse;

/**
 * Internal audit reads with reference IDs; not an authorization boundary.
 * Callers enforce visibility and derive actor/target filters from trusted context.
 * Reference-free historical rows cannot be assigned an identity by these filters.
 * No foreign display data is loaded and no HTTP endpoint is supplied.
 */
public interface AuditQueryService {
	PageResponse<AdminLogView> findAdminLogs(AdminLogQuery query);
	PageResponse<ModerationLogView> findModerationLogs(ModerationLogQuery query);
	/** Positive ID; empty when absent. Caller must authorize access before disclosing the result. */
	Optional<AdminLogView> findAdminLog(long id);
	/** Positive ID; caller must authorize access from trusted context. */
	Optional<ModerationLogView> findModerationLog(long id);
}
