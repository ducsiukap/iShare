package vn.ishare.user.service.interfaces;

import java.util.Optional;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.response.ViewerContext;

public interface ViewerAccessService {
     ViewerContext resolveViewer(Optional<CurrentUser> actor);
}
