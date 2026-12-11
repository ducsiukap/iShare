package vn.ishare.user.service.interfaces;
import java.time.Instant;
import vn.ishare.user.dto.internal.UserIdPage;
public interface UserLifecycleQueryService {UserIdPage warningCandidates(Instant now,long afterId,int limit);UserIdPage deletionCandidates(Instant now,long afterId,int limit);}
