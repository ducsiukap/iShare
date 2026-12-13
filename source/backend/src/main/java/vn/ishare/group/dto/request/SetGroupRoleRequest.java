package vn.ishare.group.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import vn.ishare.group.enums.GroupRole;

@JsonIgnoreProperties(ignoreUnknown = false)
public record SetGroupRoleRequest(@NotNull GroupRole role) {}
