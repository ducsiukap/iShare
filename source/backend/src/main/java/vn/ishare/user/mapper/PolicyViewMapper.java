package vn.ishare.user.mapper;

import org.mapstruct.*;
import vn.ishare.user.entity.PolicyVersion;
import vn.ishare.user.dto.response.PolicyView;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PolicyViewMapper {
    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "id", source = "id")
    @Mapping(target = "version", source = "version")
    @Mapping(target = "content", source = "content")
    @Mapping(target = "releasedAt", source = "releasedAt")
    PolicyView map(PolicyVersion policy);
}
