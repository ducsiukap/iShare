package vn.ishare.user.service.interfaces;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.request.SetupRequest;
import vn.ishare.user.dto.response.SessionSnapshot;
/** User-owned profile service; T14 extends this same owner with edit operations. */
public interface ProfileService { SessionSnapshot completeSetup(CurrentUser actor,SetupRequest request);  vn.ishare.user.dto.response.EditProfileView editForm(CurrentUser actor);
 vn.ishare.user.dto.response.ProfileEditResult update(CurrentUser actor,vn.ishare.user.dto.request.ProfilePatch patch);

}
