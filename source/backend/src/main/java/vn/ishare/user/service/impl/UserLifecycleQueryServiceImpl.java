package vn.ishare.user.service.impl;

import java.time.*;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import vn.ishare.user.repository.UserRepository;
import vn.ishare.user.dto.internal.*;
import vn.ishare.user.service.interfaces.UserLifecycleQueryService;

@Service
@Transactional(readOnly = true)
public class UserLifecycleQueryServiceImpl implements UserLifecycleQueryService {
     private final UserRepository users;

     public UserLifecycleQueryServiceImpl(UserRepository users) {
          this.users = users;
     }

     private static void validate(long after, int limit) {
          if (after < 0 || limit < 1 || limit > 100)
               throw new IllegalArgumentException("Invalid lifecycle page");
     }

     private static UserIdPage page(List<LifecycleCycle> items, int limit) {
          return new UserIdPage(items, items.size() == limit ? items.getLast().userId() : null);
     }

     public UserIdPage warningCandidates(Instant now, long after, int limit) {
          validate(after, limit);
          return page(users.warningCandidates(after, now.minus(Duration.ofDays(13)), now.minus(Duration.ofDays(14)),
                    PageRequest.of(0, limit)), limit);
     }

     public UserIdPage deletionCandidates(Instant now, long after, int limit) {
          validate(after, limit);
          return page(users.deletionCandidates(after, now.minus(Duration.ofDays(14)), PageRequest.of(0, limit)), limit);
     }
}
