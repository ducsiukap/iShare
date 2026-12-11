package vn.ishare.user.validation;

import java.util.List;
import vn.ishare.common.exception.ApiExceptionHandler.ValidationError;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;

/** Shared new-password constraints; login must not apply new-password length rules. */
public final class PasswordRules {
    private PasswordRules() {}
    public static void requireNewPassword(String raw, String repeat) {
        if (raw == null || raw.length() > 128 || !isWellFormedUnicode(raw) || raw.codePointCount(0, raw.length()) < 8
                || raw.codePointCount(0, raw.length()) > 64)
            throw invalid("newPassword", "Mật khẩu phải dài từ 8 đến 64 ký tự hợp lệ.");
        if (!raw.equals(repeat)) throw invalid("repeatPassword", "Mật khẩu nhập lại chưa khớp.");
    }

    /** Also used by the encoder so login cannot hash malformed UTF-16 as a replacement character. */
    public static boolean isWellFormedUnicode(String raw) {
        if (raw == null) return false;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (Character.isHighSurrogate(c)) {
                if (++i >= raw.length() || !Character.isLowSurrogate(raw.charAt(i))) return false;
            } else if (Character.isLowSurrogate(c)) return false;
        }
        return true;
    }
    static BusinessException invalid(String field, String message) {
        return new BusinessException(CommonErrorCode.VALIDATION_FAILED)
            .with("errors", List.of(new ValidationError(field, message)));
    }
}
