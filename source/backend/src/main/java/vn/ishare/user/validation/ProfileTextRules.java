package vn.ishare.user.validation;

import java.util.regex.Pattern;

/** Shared identity rules for setup/edit; bio grapheme counting remains a separate concern. */
public final class ProfileTextRules {
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_]{3,20}");
    private static final Pattern DISPLAY = Pattern.compile("(?:[\\p{L}\\p{Nd}]\\p{M}*|[ .,\\-_'()])+");
    private ProfileTextRules() {}
    public static String username(String raw) {
        if (raw == null || !USERNAME.matcher(raw).matches())
            throw PasswordRules.invalid("username", "Tên người dùng phải gồm 3–20 chữ cái không dấu, chữ số hoặc dấu gạch dưới.");
        return raw;
    }
    public static String displayName(String raw) {
        String value = raw == null ? "" : raw.strip();
        if (value.isEmpty() || value.codePointCount(0, value.length()) > 50 || !DISPLAY.matcher(value).matches())
            throw PasswordRules.invalid("displayName", "Tên hiển thị phải gồm 1–50 ký tự được cho phép.");
        return value;
    }
}
