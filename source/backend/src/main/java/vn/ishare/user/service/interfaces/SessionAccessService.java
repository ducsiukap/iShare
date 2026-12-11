package vn.ishare.user.service.interfaces;

import java.time.Instant;

public interface SessionAccessService {
    boolean valid(long userId,long sid,Instant now);
}
