package vn.ishare.user.dto.response;
import vn.ishare.user.enums.UserRole;
public record ViewerContext(Long userId,UserRole role,AccessView access) {public boolean authenticated(){return userId!=null;}}
