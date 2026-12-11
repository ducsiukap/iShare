package vn.ishare.user.dto.response;
import vn.ishare.user.enums.AccountStatus;
/** contentVisible is only a lifecycle author gate, never authorization for a post/group.
 * COMMENT/CHAT consumers retain original text and use the masked identity; they must not drop
 * text merely because this flag is false. Other owner permissions always apply independently.
 */
public record UserPresentation(long userId,AccountStatus accountStatus,String displayName,String avatarUrl,boolean contentVisible) {}
