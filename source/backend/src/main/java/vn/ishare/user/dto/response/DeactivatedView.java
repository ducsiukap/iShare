package vn.ishare.user.dto.response;
import java.time.Instant;
public record DeactivatedView(String status,Instant reactivationEndsAt) {}
