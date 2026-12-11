package vn.ishare.workflow.service.interfaces;
import java.time.Instant;
import vn.ishare.workflow.dto.response.JobOutcome;
public interface AccountLifecycleWorkflow {JobOutcome warn(long userId,Instant cycle);}
