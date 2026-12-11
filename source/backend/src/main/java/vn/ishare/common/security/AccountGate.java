package vn.ishare.common.security;

/** Implemented by the account owner; transport must authenticate before invoking it. */
public interface AccountGate {
    GateDecision check(CurrentUser actor, RequestOperation operation);
}
