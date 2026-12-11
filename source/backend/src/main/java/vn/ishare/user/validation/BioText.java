package vn.ishare.user.validation;

import java.util.regex.Pattern;

/** Saved-value rules only. The unresolved live-counter whitespace UX is separate. */
public final class BioText {
    private static final Pattern GRAPHEME = Pattern.compile("\\X");
    private static final Pattern EDGES = Pattern.compile("\\A\\s+|\\s+\\z", Pattern.UNICODE_CHARACTER_CLASS);
    private BioText() {}
    public record BioValue(String value, int count) {}
    public static BioValue normalizeAndCount(String raw) {
        if (!PasswordRules.isWellFormedUnicode(raw)) throw PasswordRules.invalid("bio", "Giới thiệu chứa ký tự không hợp lệ.");
        String value = EDGES.matcher(raw.replace("\r\n", "\n").replace('\r', '\n')).replaceAll("");
        int count = 0;
        var matcher = GRAPHEME.matcher(value);
        while (matcher.find()) {
            if (++count > 155) throw PasswordRules.invalid("bio", "Giới thiệu không được vượt quá 155 ký tự.");
        }
        return new BioValue(value, count);
    }
}
