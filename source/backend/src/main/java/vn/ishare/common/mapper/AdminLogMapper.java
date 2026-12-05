package vn.ishare.common.mapper;

import java.time.Instant;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;
import vn.ishare.common.dto.audit.AdminEntry;
import vn.ishare.common.dto.audit.AdminLogView;
import vn.ishare.common.entity.AdminLog;

/** Every accepted scalar is mapped. Revisit this mapper with the DTO/entity when adding QU-13 references. */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
	 unmappedSourcePolicy = ReportingPolicy.ERROR, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface AdminLogMapper {
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "actionType", source = "entry.actionType")
	@Mapping(target = "reason", source = "entry.reason")
	@Mapping(target = "bySystem", source = "entry.bySystem")
	@Mapping(target = "createdAt", source = "createdAt")
	AdminLog toEntity(AdminEntry entry, Instant createdAt);

	/** Called for persisted rows; every stored scalar is exposed without traversing another entity. */
	AdminLogView toView(AdminLog log);
}
