package vn.ishare.group.dto.internal;
import java.util.List;
import vn.ishare.user.entity.User;
import vn.ishare.group.entity.Group;
/** Trusted managed references for notification foreign-key attachment only. */
public record SuccessionPlan(List<Transfer> transfers) {
 public SuccessionPlan{transfers=List.copyOf(transfers);}
 public record Transfer(User recipient,Group group) { @Override public String toString(){return "Transfer[redacted]";} }
}
