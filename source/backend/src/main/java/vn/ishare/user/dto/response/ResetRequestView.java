package vn.ishare.user.dto.response;
public record ResetRequestView(Next next) {public enum Next {CHECK_EMAIL,USE_GOOGLE,REACTIVATE}}
