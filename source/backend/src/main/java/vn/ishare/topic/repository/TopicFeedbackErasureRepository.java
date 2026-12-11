package vn.ishare.topic.repository;
import java.util.Collection;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import vn.ishare.topic.entity.TopicSuggestion;
public interface TopicFeedbackErasureRepository extends JpaRepository<TopicSuggestion,Long> {
 @Modifying(flushAutomatically=true) @Query("update TopicSuggestion t set t.author=null,t.post=null where t.author.id=:id") int byAuthor(@Param("id") long id);
 @Modifying(flushAutomatically=true) @Query("update TopicSuggestion t set t.author=null,t.post=null where t.post.id in :ids") int byPosts(@Param("ids") Collection<Long> ids);
}
