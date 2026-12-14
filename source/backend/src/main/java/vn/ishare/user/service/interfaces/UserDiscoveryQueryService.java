package vn.ishare.user.service.interfaces;
import java.util.*;import vn.ishare.user.dto.internal.DiscoveryAuthor;
public interface UserDiscoveryQueryService {Map<Long,DiscoveryAuthor> findAuthors(Collection<Long> ids);}
