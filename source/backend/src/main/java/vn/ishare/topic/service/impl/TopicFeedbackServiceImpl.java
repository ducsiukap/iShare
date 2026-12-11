package vn.ishare.topic.service.impl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.topic.repository.TopicFeedbackErasureRepository;
import vn.ishare.topic.service.interfaces.TopicFeedbackService;
@Service
public class TopicFeedbackServiceImpl implements TopicFeedbackService {
 private final TopicFeedbackErasureRepository rows;public TopicFeedbackServiceImpl(TopicFeedbackErasureRepository rows){this.rows=rows;}
 @Transactional(propagation=Propagation.MANDATORY) public long anonymizeFeedback(long id,java.util.List<Long> posts){long count=rows.byAuthor(id);for(int start=0;start<posts.size();start+=500)count+=rows.byPosts(posts.subList(start,Math.min(start+500,posts.size())));return count;}
}
