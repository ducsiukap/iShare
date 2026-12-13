package vn.ishare.post.service.impl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.post.repository.PostErasureRepository;
import vn.ishare.post.service.interfaces.PostErasureService;
@Service
public class PostErasureServiceImpl implements PostErasureService {
 private final PostErasureRepository rows;public PostErasureServiceImpl(PostErasureRepository rows){this.rows=rows;}
 @Transactional(propagation=Propagation.MANDATORY) public long anonymizeGivenUpvotes(long id){return rows.anonymize(id)+rows.anonymizeHistory(id);}
 @Transactional(propagation=Propagation.MANDATORY) public java.util.List<Long> authoredPostIds(long id){return rows.authoredPostIds(id);}
}
