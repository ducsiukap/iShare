package vn.ishare.common.service.interfaces;

import java.util.Optional;
import vn.ishare.common.dto.audit.AdminLogQuery;
import vn.ishare.common.dto.audit.AdminLogView;
import vn.ishare.common.dto.audit.ModerationLogQuery;
import vn.ishare.common.dto.audit.ModerationLogView;
import vn.ishare.common.dto.response.PageResponse;

/**
 * Internal scalar read capability under QU-13; not an authorization boundary.
 * No actor/target filtering or identity result is supplied until FK mappings/contracts are restored.
 * This stage cannot support moderator-own or appeal-scoped visibility under FR-M08-17.
 * Administration must not open such routes or mistake an unfiltered scalar query for an authorized scope.
 * The caller owns access checks; no foreign-table queries/lazy display enrichment are performed.
 */
public interface AuditQueryService {
	PageResponse<AdminLogView> findAdminLogs(AdminLogQuery query);
	PageResponse<ModerationLogView> findModerationLogs(ModerationLogQuery query);
	/** Positive ID; empty when absent. Caller must authorize access before disclosing the result. */
	Optional<AdminLogView> findAdminLog(long id);
	/** Positive ID; caller must authorize from trusted context, not from currently absent actor/target data. */
	Optional<ModerationLogView> findModerationLog(long id);
}
