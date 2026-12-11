package vn.ishare.common.security;

/** Trusted endpoint classification; never bind an operation from client input. */
public enum RequestOperation {
    SESSION_SNAPSHOT, READ_VERIFICATION_STATUS, RESEND_VERIFICATION, COMPLETE_SETUP, ACCEPT_POLICY, DEACTIVATE_SELF,
    CHANGE_AVATAR, LOGOUT, READ_CURRENT_BAN, SUBMIT_CURRENT_BAN_APPEAL, APP, MODERATOR, ADMIN
}
