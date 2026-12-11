package vn.ishare.user.service.interfaces;
import java.time.Instant;
import java.util.Optional;
import vn.ishare.user.dto.internal.DeletionWarningContext;
public interface UserLifecycleService {Optional<DeletionWarningContext> prepareWarning(long userId,Instant cycle);Optional<String> warningEmailAddress(long userId,Instant cycle); java.util.Optional<vn.ishare.user.dto.internal.PurgeContext> preparePurge(long id,java.time.Instant cycle);
 java.util.List<Long> eraseOwnedData(long id);

}
