package vn.ishare.user.dto.internal;
import java.time.Instant;
public sealed interface PreparedCode {
 Instant requestNow();
 record NoSend(Instant requestNow) implements PreparedCode {}
 record Send(String email,String rawCode,Instant requestNow) implements PreparedCode {
  @Override public String toString(){return "PreparedCode.Send[redacted]";}
 }
}
