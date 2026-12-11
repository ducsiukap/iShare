package vn.ishare.group.service.interfaces;
import java.time.Instant;
import vn.ishare.group.dto.internal.SuccessionPlan;
public interface GroupAccountLifecycleService {SuccessionPlan onDeactivated(long userId,Instant now);}
