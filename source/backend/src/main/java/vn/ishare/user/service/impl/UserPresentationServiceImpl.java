package vn.ishare.user.service.impl;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.*;
import vn.ishare.user.dto.response.*;
import vn.ishare.user.repository.UserRepository;
import vn.ishare.user.service.interfaces.UserPresentationService;

@Service
@Transactional(readOnly = true)
public class UserPresentationServiceImpl implements UserPresentationService {
     private final UserRepository users;

     public UserPresentationServiceImpl(UserRepository users) {
          this.users = users;
     }

     public Map<Long, UserPresentation> present(Set<Long> ids, ViewerContext viewer, Surface surface) {
          if (ids == null || ids.size() > 200 || ids.stream().anyMatch(id -> id == null || id <= 0))
               throw new BusinessException(CommonErrorCode.BAD_REQUEST);
          if (ids.isEmpty())
               return Map.of();
          var result = new HashMap<Long, UserPresentation>();
          for (var row : users.presentationSnapshots(ids))
               result.put(row.userId(), UserPresentationPolicy.map(row, viewer, surface));
          if (!result.keySet().equals(ids))
               throw new BusinessException(CommonErrorCode.NOT_FOUND);
          return new UserPresentationBatch(result).users();
     }
}
