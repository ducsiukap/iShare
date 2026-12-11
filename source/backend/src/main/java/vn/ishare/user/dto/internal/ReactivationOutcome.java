package vn.ishare.user.dto.internal;
import java.util.List;
import vn.ishare.user.dto.response.AuthView;
public sealed interface ReactivationOutcome {
 record WrongCode(int remainingAttempts) implements ReactivationOutcome {}
 record CodeInvalidated() implements ReactivationOutcome {}
 record Active(AuthView auth,long userId,List<Long> oldSids) implements ReactivationOutcome {
  public Active {oldSids=List.copyOf(oldSids);}
  @Override public String toString(){return "ReactivationOutcome.Active[redacted]";}
 }
}
