package vn.ishare.workflow.service.interfaces;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.response.DeactivatedView;
public interface DeactivationWorkflow {DeactivatedView deactivate(CurrentUser actor);}
