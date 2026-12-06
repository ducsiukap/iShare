package vn.ishare.common.mapper;

import java.time.Instant;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;
import vn.ishare.common.dto.audit.ModerationEntry;
import vn.ishare.common.dto.audit.ModerationLogView;
import vn.ishare.common.entity.ModerationLog;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
	uses = AuditReferenceMapper.class, injectionStrategy = InjectionStrategy.CONSTRUCTOR,
	unmappedSourcePolicy = ReportingPolicy.ERROR, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ModerationLogMapper {
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "actionType", source = "entry.actionType")
	@Mapping(target = "reason", source = "entry.reason")
	@Mapping(target = "byAi", source = "entry.byAi")
	@Mapping(target = "createdAt", source = "createdAt")
	@Mapping(target = "actor", source = "entry.actorId", qualifiedByName = "userReference")
	@Mapping(target = "targetUser", source = "entry.targetUserId", qualifiedByName = "userReference")
	@Mapping(target = "post", source = "entry.postId", qualifiedByName = "postReference")
	@Mapping(target = "comment", source = "entry.commentId", qualifiedByName = "commentReference")
	@Mapping(target = "group", source = "entry.groupId", qualifiedByName = "groupReference")
	@Mapping(target = "tag", source = "entry.tagId", qualifiedByName = "tagReference")
	@Mapping(target = "reportCase", source = "entry.reportCaseId", qualifiedByName = "reportCaseReference")
	ModerationLog toEntity(ModerationEntry entry, Instant createdAt);

	@Mapping(target = "actorId", source = "actor", qualifiedByName = "auditReferenceId")
	@Mapping(target = "targetUserId", source = "targetUser", qualifiedByName = "auditReferenceId")
	@Mapping(target = "postId", source = "post", qualifiedByName = "auditReferenceId")
	@Mapping(target = "commentId", source = "comment", qualifiedByName = "auditReferenceId")
	@Mapping(target = "groupId", source = "group", qualifiedByName = "auditReferenceId")
	@Mapping(target = "tagId", source = "tag", qualifiedByName = "auditReferenceId")
	@Mapping(target = "reportCaseId", source = "reportCase", qualifiedByName = "auditReferenceId")
	ModerationLogView toView(ModerationLog log);
}
