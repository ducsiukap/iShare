package vn.ishare.post.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.post.entity.Upvote;

public interface UpvoteRepository extends JpaRepository<Upvote, Long> {

	Optional<Upvote> findByUpvoterIdAndPostId(long upvoterId, long postId);

	Optional<Upvote> findByUpvoterIdAndCommentId(long upvoterId, long commentId);

	@Query("select count(u) from Upvote u where u.post.id = :postId")
	long countForPost(@Param("postId") long postId);

	@Query("select count(u) from Upvote u where u.comment.id = :commentId")
	long countForComment(@Param("commentId") long commentId);
}
