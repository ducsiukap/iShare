package vn.ishare.workflow.service.interfaces;
import java.util.Optional;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.workflow.dto.response.ProfileView;
public interface ProfileReadWorkflow {ProfileView view(String username,Optional<CurrentUser> actor);}
