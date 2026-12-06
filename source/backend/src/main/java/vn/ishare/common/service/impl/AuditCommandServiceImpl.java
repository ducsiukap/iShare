package vn.ishare.common.service.impl;

import java.time.Clock;
import java.util.Objects;
import org.springframework.stereotype.Service;
import vn.ishare.common.dto.audit.AdminEntry;
import vn.ishare.common.dto.audit.ModerationEntry;
import vn.ishare.common.mapper.AdminLogMapper;
import vn.ishare.common.mapper.ModerationLogMapper;
import vn.ishare.common.repository.AdminLogRepository;
import vn.ishare.common.repository.ModerationLogRepository;
import vn.ishare.common.service.interfaces.AuditCommandService;

/**
 * Append implementation with reference IDs. No service-level transaction/event/retry orchestration.
 * Repository save uses normal Spring Data semantics; an outer caller transaction is not committed here.
 * Failures propagate; reference creation does not authorize or check the existence of its target.
 */
@Service
public class AuditCommandServiceImpl implements AuditCommandService {
	private final Clock clock;
	private final AdminLogRepository adminLogs;
	private final ModerationLogRepository moderationLogs;
	private final AdminLogMapper adminMapper;
	private final ModerationLogMapper moderationMapper;

	public AuditCommandServiceImpl(Clock clock, AdminLogRepository adminLogs,
		ModerationLogRepository moderationLogs, AdminLogMapper adminMapper, ModerationLogMapper moderationMapper) {
		this.clock = clock;
		this.adminLogs = adminLogs;
		this.moderationLogs = moderationLogs;
		this.adminMapper = adminMapper;
		this.moderationMapper = moderationMapper;
	}

	@Override public void admin(AdminEntry entry) {
		Objects.requireNonNull(entry, "Dữ liệu nhật ký Admin không được trống");
		adminLogs.save(adminMapper.toEntity(entry, clock.instant()));
	}

	@Override public void moderation(ModerationEntry entry) {
		Objects.requireNonNull(entry, "Dữ liệu nhật ký kiểm duyệt không được trống");
		moderationLogs.save(moderationMapper.toEntity(entry, clock.instant()));
	}
}
