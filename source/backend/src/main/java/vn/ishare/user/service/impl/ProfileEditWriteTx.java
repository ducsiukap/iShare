package vn.ishare.user.service.impl;

import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.exception.*;
import vn.ishare.common.exception.ApiExceptionHandler.ValidationError;
import vn.ishare.user.dto.request.ProfilePatch;
import vn.ishare.user.dto.response.*;
import vn.ishare.user.entity.*;
import vn.ishare.user.enums.Destination;
import vn.ishare.user.repository.*;
import vn.ishare.user.mapper.ProfileEditMapper;
import vn.ishare.user.service.interfaces.SessionService;
import vn.ishare.user.validation.*;

@Service
public class ProfileEditWriteTx {
     private final UserRepository users;
     private final ProfileRepository profiles;
     private final SessionService sessions;
     private final Clock clock;
     private final ProfileEditMapper mapper;

     public ProfileEditWriteTx(UserRepository users, ProfileRepository profiles, SessionService sessions, Clock clock,
               ProfileEditMapper mapper) {
          this.users = users;
          this.profiles = profiles;
          this.sessions = sessions;
          this.clock = clock;
          this.mapper = mapper;
     }

     private User admitted(CurrentUser actor) {
          var user = users.findByIdForUpdate(actor.userId())
                    .orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
          sessions.requireUsable(actor, clock.instant());
          var access = sessions.accessForLockedUser(user);
          if (access.destination() != Destination.APP)
               throw new BusinessException(CommonErrorCode.ACCESS_DENIED).with("access", access);
          return user;
     }

     @Transactional
     public EditProfileView editForm(CurrentUser actor) {
          var user = admitted(actor);
          return mapper.map(user, profiles.lockForUser(actor.userId()).orElse(null));
     }

     @Transactional
     public ProfileEditResult update(CurrentUser actor, ProfilePatch patch) {
          var user = admitted(actor);
          var profile = profiles.lockForUser(actor.userId()).orElse(null);
          String username = patch.has("username") ? ProfileTextRules.username(patch.text("username"))
                    : user.getUsername();
          String display = patch.has("displayName") ? ProfileTextRules.displayName(patch.text("displayName"))
                    : user.getDisplayName();
          String bio = patch.has("bio") ? BioText.normalizeAndCount(patch.text("bio")).value()
                    : profile == null ? null : profile.getBio();
          var grade = patch.has("gradeLevel") ? patch.grade() : profile == null ? null : profile.getGradeLevel();
          if (patch.has("username") && users.existsByUsernameIgnoreCaseAndIdNot(username, actor.userId()))
               throw usernameConflict();
          if (patch.has("username") || patch.has("displayName"))
               user.renameProfile(username, display);
          if (patch.has("bio") || patch.has("gradeLevel")) {
               if (profile == null)
                    profile = new Profile(null, null, null, user);
               profile.updateText(bio, grade);
               profiles.saveAndFlush(profile);
          }
          users.flush();
          return new ProfileEditResult(mapper.map(user, profile), "/u/" + username);
     }

     public static BusinessException usernameConflict() {
          return new BusinessException(CommonErrorCode.CONFLICT).with("errors",
                    List.of(new ValidationError("username", "Tên người dùng đã được sử dụng.")));
     }
}
