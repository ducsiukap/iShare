package vn.ishare.common.mapper;

import java.time.Instant;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;
import vn.ishare.common.dto.audit.AdminEntry;
import vn.ishare.common.dto.audit.AdminLogView;
import vn.ishare.common.entity.AdminLog;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
	uses = AuditReferenceMapper.class, injectionStrategy = InjectionStrategy.CONSTRUCTOR,
	unmappedSourcePolicy = ReportingPolicy.ERROR, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface AdminLogMapper {
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "actionType", source = "entry.actionType")
	@Mapping(target = "reason", source = "entry.reason")
	@Mapping(target = "bySystem", source = "entry.bySystem")
	@Mapping(target = "createdAt", source = "createdAt")
	@Mapping(target = "actor", source = "entry.actorId", qualifiedByName = "userReference")
	@Mapping(target = "targetUser", source = "entry.targetUserId", qualifiedByName = "userReference")
	@Mapping(target = "configSwitch", source = "entry.configSwitchId", qualifiedByName = "configSwitchReference")
	@Mapping(target = "banner", source = "entry.bannerId", qualifiedByName = "bannerReference")
	@Mapping(target = "post", source = "entry.postId", qualifiedByName = "postReference")
	@Mapping(target = "comment", source = "entry.commentId", qualifiedByName = "commentReference")
	@Mapping(target = "group", source = "entry.groupId", qualifiedByName = "groupReference")
	@Mapping(target = "reportCase", source = "entry.reportCaseId", qualifiedByName = "reportCaseReference")
	@Mapping(target = "appeal", source = "entry.appealId", qualifiedByName = "appealReference")
	@Mapping(target = "topic", source = "entry.topicId", qualifiedByName = "topicReference")
	@Mapping(target = "tag", source = "entry.tagId", qualifiedByName = "tagReference")
	AdminLog toEntity(AdminEntry entry, Instant createdAt);

	@Mapping(target = "actorId", source = "actor", qualifiedByName = "auditReferenceId")
	@Mapping(target = "targetUserId", source = "targetUser", qualifiedByName = "auditReferenceId")
	@Mapping(target = "configSwitchId", source = "configSwitch", qualifiedByName = "auditReferenceId")
	@Mapping(target = "bannerId", source = "banner", qualifiedByName = "auditReferenceId")
	@Mapping(target = "postId", source = "post", qualifiedByName = "auditReferenceId")
	@Mapping(target = "commentId", source = "comment", qualifiedByName = "auditReferenceId")
	@Mapping(target = "groupId", source = "group", qualifiedByName = "auditReferenceId")
	@Mapping(target = "reportCaseId", source = "reportCase", qualifiedByName = "auditReferenceId")
	@Mapping(target = "appealId", source = "appeal", qualifiedByName = "auditReferenceId")
	@Mapping(target = "topicId", source = "topic", qualifiedByName = "auditReferenceId")
	@Mapping(target = "tagId", source = "tag", qualifiedByName = "auditReferenceId")
	AdminLogView toView(AdminLog log);
}
