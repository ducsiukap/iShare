package vn.ishare.workflow.service.interfaces;
import java.time.Instant;
import vn.ishare.workflow.dto.response.JobOutcome;
/** T19 supplies the actual erasure implementation; no placeholder success bean exists. */
public interface AccountPurgeHandler {JobOutcome purge(long userId,Instant cycle);}
