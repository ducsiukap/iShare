package vn.ishare.common.service.interfaces;
import java.util.List;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import vn.ishare.common.security.CurrentUser;
public interface AuthenticatedStreamService {
 SseEmitter open(CurrentUser actor);
 void closeSession(long userId,long sid);
 default void closeSessions(long userId,List<Long> sids){for(long sid:sids)closeSession(userId,sid);}
}
