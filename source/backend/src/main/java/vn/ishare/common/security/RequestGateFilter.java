package vn.ishare.common.security;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.ishare.common.config.JwtConfiguration;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.common.web.ApiResponseWriter;

/** Security-chain-only filter; DB grants replace token roles before URL authorization. */
public final class RequestGateFilter extends OncePerRequestFilter {
    private final AccountGate gate;
    private final ApiResponseWriter writer;
    public RequestGateFilter(AccountGate gate,ApiResponseWriter writer) { this.gate=gate; this.writer=writer; }
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)
            throws ServletException,IOException {
        var auth=SecurityContextHolder.getContext().getAuthentication();
        if (!(auth instanceof JwtAuthenticationToken jwt)) { chain.doFilter(request,response); return; }
        CurrentUser actor;
        try { actor=new CurrentUser(JwtConfiguration.positiveId(jwt.getToken().getSubject()),
            JwtConfiguration.positiveId(String.valueOf(jwt.getToken().getClaims().get("sid")))); }
        catch (IllegalArgumentException invalid) { writer.write(response,CommonErrorCode.UNAUTHENTICATED,null); return; }
        GateDecision decision;
        try { decision=gate.check(actor,operation(request)); }
        catch (RuntimeException unavailable) { writer.write(response,CommonErrorCode.SERVICE_UNAVAILABLE,null); return; }
        if (!decision.allowed()) {
            var error=switch(decision.status()) {
                case 401 -> CommonErrorCode.UNAUTHENTICATED;
                case 403 -> CommonErrorCode.ACCESS_DENIED;
                default -> CommonErrorCode.SERVICE_UNAVAILABLE;
            };
            writer.write(response,error,decision.data().isEmpty() ? null : decision.data()); return;
        }
        request.setAttribute(CurrentUser.class.getName(),actor);
        var current=new JwtAuthenticationToken(jwt.getToken(),decision.authorities().stream().map(SimpleGrantedAuthority::new).toList());
        var context=SecurityContextHolder.createEmptyContext(); context.setAuthentication(current); SecurityContextHolder.setContext(context);
        chain.doFilter(request,response);
    }
    private static RequestOperation operation(HttpServletRequest request) {
        String path=request.getRequestURI().substring(request.getContextPath().length());
        String method=request.getMethod();
        if (path.equals(ApiPaths.V1 + "/me") && method.equals("GET")) return RequestOperation.SESSION_SNAPSHOT;
        if (path.equals(ApiPaths.V1 + "/me/verification") && method.equals("GET")) return RequestOperation.READ_VERIFICATION_STATUS;
        if (path.equals(ApiPaths.V1 + "/auth/logout") && method.equals("POST")) return RequestOperation.LOGOUT;
        if (path.equals(ApiPaths.V1 + "/auth/register/resend") && method.equals("POST")) return RequestOperation.RESEND_VERIFICATION;
        if (path.equals(ApiPaths.V1 + "/me/avatar") && method.equals("PUT")) return RequestOperation.CHANGE_AVATAR;
        if (path.equals(ApiPaths.V1 + "/me/setup") && method.equals("PUT")) return RequestOperation.COMPLETE_SETUP;
        if (path.equals(ApiPaths.V1 + "/me/policy-consent") && method.equals("POST")) return RequestOperation.ACCEPT_POLICY;
        if (path.equals(ApiPaths.V1 + "/me/deactivate") && method.equals("POST")) return RequestOperation.DEACTIVATE_SELF;
        if (path.equals(ApiPaths.V1 + "/me/ban") && method.equals("GET")) return RequestOperation.READ_CURRENT_BAN;
        // Appeal owner must supply a context-aware entry; no broad appeal prefix is opened here.
        if (path.equals(ApiPaths.ADMIN) || path.startsWith(ApiPaths.ADMIN + "/")) return RequestOperation.ADMIN;
        if (path.equals(ApiPaths.MOD) || path.startsWith(ApiPaths.MOD + "/")) return RequestOperation.MODERATOR;
        return RequestOperation.APP;
    }
}
