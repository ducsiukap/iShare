package vn.ishare.common.web;

import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.*;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.exception.*;

/** Binds only verified server request state; userId/sid query parameters never supply authority. */
public final class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver {
    @Override public boolean supportsParameter(MethodParameter parameter) { return parameter.getParameterType()==CurrentUser.class; }
    @Override public Object resolveArgument(MethodParameter parameter,ModelAndViewContainer container,
            NativeWebRequest request,WebDataBinderFactory binder) {
        Object actor=request.getAttribute(CurrentUser.class.getName(),NativeWebRequest.SCOPE_REQUEST);
        if (!(actor instanceof CurrentUser)) throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
        return actor;
    }
}
