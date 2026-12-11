package vn.ishare.user.dto.internal;
import vn.ishare.user.dto.response.ResetRequestView;
public sealed interface PreparedReset {
 record NoSend(ResetRequestView.Next next) implements PreparedReset {}
 record Send(String email,String rawToken) implements PreparedReset {
  @Override public String toString(){return "PreparedReset.Send[redacted]";}
 }
}
