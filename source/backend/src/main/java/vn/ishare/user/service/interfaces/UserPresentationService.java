package vn.ishare.user.service.interfaces;

import java.util.*;
import vn.ishare.user.dto.response.*;

public interface UserPresentationService {
     enum Surface {
          POST, COMMENT, CHAT, PROFILE, NOTIFICATION
     }

     default Map<Long, UserPresentation> present(Set<Long> ids, ViewerContext viewer) {
          return present(ids, viewer, Surface.POST);
     }

     /**
      * Max200 IDs; missing identity fails closed. ViewerContext must come from
      * ViewerAccessService.
      */
     Map<Long, UserPresentation> present(Set<Long> ids, ViewerContext viewer, Surface surface);
}
