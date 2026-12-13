package vn.ishare.post.repository;
import java.util.List;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import vn.ishare.post.entity.Upvote;
public interface PostErasureRepository extends JpaRepository<Upvote,Long> {
 @Modifying(flushAutomatically=true) @Query("update Upvote u set u.upvoter=null where u.upvoter.id=:id") int anonymize(@Param("id") long id);
 @Modifying(flushAutomatically=true) @Query("update UpvoteChange c set c.giverId=null where c.giverId=:id") int anonymizeHistory(@Param("id") long id);
 @Query("select p.id from Post p where p.author.id=:id order by p.id") List<Long> authoredPostIds(@Param("id") long id);
}
