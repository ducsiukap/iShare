package vn.ishare.user.service.interfaces;

import java.util.Collection;
import vn.ishare.user.dto.response.UserProfileSnapshot;

public interface UserProfileQueryService {
     UserProfileSnapshot view(String username);

     void requireStillVisible(UserProfileSnapshot expected);

     long countActiveUsers(Collection<Long> ids);
}
