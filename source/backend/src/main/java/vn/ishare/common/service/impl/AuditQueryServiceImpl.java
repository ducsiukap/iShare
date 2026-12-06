package vn.ishare.common.service.impl;

import java.util.Objects;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import vn.ishare.common.dto.audit.AdminLogQuery;
import vn.ishare.common.dto.audit.AdminLogView;
import vn.ishare.common.dto.audit.ModerationLogQuery;
import vn.ishare.common.dto.audit.ModerationLogView;
import vn.ishare.common.dto.response.PageResponse;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.mapper.AdminLogMapper;
import vn.ishare.common.mapper.ModerationLogMapper;
import vn.ishare.common.repository.AdminLogRepository;
import vn.ishare.common.repository.ModerationLogRepository;
import vn.ishare.common.repository.specification.AuditLogSpecifications;
import vn.ishare.common.service.interfaces.AuditQueryService;

/** Internal audit reads with optional reference-ID filters. No endpoint, identity enrichment or moderator visibility inference. */
@Service
public class AuditQueryServiceImpl implements AuditQueryService {
	private static final Sort ORDER = Sort.by(Sort.Direction.DESC, "createdAt", "id");
	private final AdminLogRepository adminLogs;
	private final ModerationLogRepository moderationLogs;
	private final AdminLogMapper adminMapper;
	private final ModerationLogMapper moderationMapper;

	public AuditQueryServiceImpl(AdminLogRepository adminLogs, ModerationLogRepository moderationLogs,
		AdminLogMapper adminMapper, ModerationLogMapper moderationMapper) {
		this.adminLogs = adminLogs;
		this.moderationLogs = moderationLogs;
		this.adminMapper = adminMapper;
		this.moderationMapper = moderationMapper;
	}

	@Override public PageResponse<AdminLogView> findAdminLogs(AdminLogQuery query) {
		Objects.requireNonNull(query, "Bộ lọc nhật ký Admin không được trống");
		return PageResponse.from(adminLogs.findAll(AuditLogSpecifications.admin(query),
			PageRequest.of(query.page(), query.size(), ORDER)).map(adminMapper::toView));
	}

	@Override public PageResponse<ModerationLogView> findModerationLogs(ModerationLogQuery query) {
		Objects.requireNonNull(query, "Bộ lọc nhật ký kiểm duyệt không được trống");
		return PageResponse.from(moderationLogs.findAll(AuditLogSpecifications.moderation(query),
			PageRequest.of(query.page(), query.size(), ORDER)).map(moderationMapper::toView));
	}

	@Override public Optional<AdminLogView> findAdminLog(long id) {
		requirePositiveId(id);
		return adminLogs.findById(id).map(adminMapper::toView);
	}

	@Override public Optional<ModerationLogView> findModerationLog(long id) {
		requirePositiveId(id);
		return moderationLogs.findById(id).map(moderationMapper::toView);
	}

	private static void requirePositiveId(long id) {
		if (id <= 0) throw new BusinessException(CommonErrorCode.BAD_REQUEST, "ID nhật ký phải là số dương");
	}
}
