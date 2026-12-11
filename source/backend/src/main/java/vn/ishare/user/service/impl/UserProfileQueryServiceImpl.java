package vn.ishare.user.service.impl;

import java.util.Collection;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.user.repository.UserRepository;
import vn.ishare.user.dto.response.UserProfileSnapshot;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.service.interfaces.UserProfileQueryService;
import vn.ishare.common.exception.*;

@Service
@Transactional(readOnly = true)
public class UserProfileQueryServiceImpl implements UserProfileQueryService {
     private final UserRepository users;

     public UserProfileQueryServiceImpl(UserRepository users) {
          this.users = users;
     }

     public UserProfileSnapshot view(String username) {
          return visible(users.publicProfile(username).orElseThrow(UserProfileQueryServiceImpl::missing));
     }

     public void requireStillVisible(UserProfileSnapshot expected) {
          var current = visible(
                    users.publicProfileById(expected.userId()).orElseThrow(UserProfileQueryServiceImpl::missing));
          if (!expected.equals(current))
               throw new BusinessException(CommonErrorCode.CONFLICT);
     }

     public long countActiveUsers(Collection<Long> ids) {
          return ids.isEmpty() ? 0 : users.countActiveProfileUsers(ids);
     }

     private static UserProfileSnapshot visible(UserProfileSnapshot value) {
          if (value.status() != AccountStatus.ACTIVE && value.status() != AccountStatus.BANNED)
               throw missing();
          return value;
     }

     private static BusinessException missing() {
          return new BusinessException(CommonErrorCode.NOT_FOUND);
     }
}
