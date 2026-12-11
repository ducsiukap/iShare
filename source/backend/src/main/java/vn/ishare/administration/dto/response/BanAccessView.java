package vn.ishare.administration.dto.response;
import java.time.Instant;
import org.jspecify.annotations.Nullable;
public record BanAccessView(long banId,String reason,String kind,Instant startedAt,@Nullable Instant endsAt,Instant appealDeadline,boolean appealable,String appealStatus,@Nullable String appealReason,Instant serverNow) {}
