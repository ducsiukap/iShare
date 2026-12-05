package vn.ishare.common.mapper;

import java.time.Instant;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;
import vn.ishare.common.dto.audit.ModerationEntry;
import vn.ishare.common.dto.audit.ModerationLogView;
import vn.ishare.common.entity.ModerationLog;

/** Every accepted scalar is mapped. No entity stub or foreign-table lookup is performed. */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
	 unmappedSourcePolicy = ReportingPolicy.ERROR, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ModerationLogMapper {
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "actionType", source = "entry.actionType")
	@Mapping(target = "reason", source = "entry.reason")
	@Mapping(target = "byAi", source = "entry.byAi")
	@Mapping(target = "createdAt", source = "createdAt")
	ModerationLog toEntity(ModerationEntry entry, Instant createdAt);

	/** Called for persisted rows; every stored scalar is exposed without traversing another entity. */
	ModerationLogView toView(ModerationLog log);
}
