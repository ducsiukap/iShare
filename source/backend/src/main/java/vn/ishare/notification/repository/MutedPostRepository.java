package vn.ishare.notification.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.notification.entity.MutedPost;

public interface MutedPostRepository extends JpaRepository<MutedPost, Long> {

	Optional<MutedPost> findByUserIdAndPostId(long userId, long postId);

	boolean existsByUserIdAndPostId(long userId, long postId);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from MutedPost m where m.user.id = :userId and m.post.id = :postId")
	long deleteByUserIdAndPostId(@Param("userId") long userId, @Param("postId") long postId);
}
