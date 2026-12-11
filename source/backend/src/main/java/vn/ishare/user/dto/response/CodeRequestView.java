package vn.ishare.user.dto.response;
import java.time.Instant;
public record CodeRequestView(String next,Instant nextResendAt,Instant serverNow) {}
