package vn.ishare.user.service.interfaces;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.internal.DeactivationContext;
public interface AccountService {DeactivationContext deactivateSelf(CurrentUser actor);}
