package vn.ishare.user.mapper;

import org.mapstruct.*;
import vn.ishare.user.dto.response.SessionUser;
import vn.ishare.user.entity.User;

/** Whitelist only; no lazy relationship is traversed for a session response. */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface SessionUserMapper {
    @Mapping(target = "id", source = "user.id")
    @Mapping(target = "username", source = "user.username")
    @Mapping(target = "displayName", source = "user.displayName")
    @Mapping(target = "role", source = "user.role")
    @Mapping(target = "avatarUrl", source = "avatarUrl")
    SessionUser map(User user, String avatarUrl);
}
