package vn.ishare.interaction.repository;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import vn.ishare.interaction.entity.Bookmark;
public interface InteractionErasureRepository extends JpaRepository<Bookmark,Long> {
 @Modifying(flushAutomatically=true) @Query("delete from Bookmark b where b.user.id=:id") int eraseBookmarks(@Param("id") long id);
 @Modifying(flushAutomatically=true) @Query("delete from Bookmark b where b.post.id=:postId") int eraseBookmarksByPostId(@Param("postId") long postId);
 @Modifying(flushAutomatically=true) @Query("delete from Follow f where f.follower.id=:id or f.followedUser.id=:id") int eraseFollows(@Param("id") long id);
}
