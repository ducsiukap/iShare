package vn.ishare.user.service.impl;

import vn.ishare.common.exception.*;
import vn.ishare.user.dto.internal.PresentationSnapshot;
import vn.ishare.user.dto.response.*;
import vn.ishare.user.enums.*;
import vn.ishare.user.service.interfaces.UserPresentationService.Surface;

public final class UserPresentationPolicy {
     private UserPresentationPolicy() {
     }

     public static UserPresentation map(PresentationSnapshot row, ViewerContext viewer, Surface surface) {
          if (viewer == null || surface == null || (viewer.authenticated()
                    && (viewer.access() == null || viewer.access().destination() != Destination.APP)))
               throw new BusinessException(CommonErrorCode.ACCESS_DENIED);
          boolean privileged = viewer.authenticated()
                    && (viewer.role() == UserRole.MODERATOR || viewer.role() == UserRole.ADMIN);
          String name = row.displayName() == null ? row.username() : row.displayName(), avatar = row.avatarUrl();
          boolean visible = true;
          if (row.status() == AccountStatus.DELETED) {
               name = "[Người dùng đã xóa]";
               avatar = null;
               visible = false;
          } else if (row.status() == AccountStatus.DEACTIVATED) {
               visible = surface == Surface.POST && privileged;
               if (!visible) {
                    name = "Tài khoản tạm thời vô hiệu hoá";
                    avatar = null;
               }
          }
          return new UserPresentation(row.userId(), row.status(), name, avatar, visible);
     }
}
