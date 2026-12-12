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

	@Query("select u.comment.id as commentId, count(u.id) as count from Upvote u where u.comment.id in :commentIds group by u.comment.id")
	java.util.List<CommentCount> countForComments(@Param("commentIds") java.util.List<Long> commentIds);

	@Query("select u.comment.id from Upvote u where u.upvoter.id = :viewerId and u.comment.id in :commentIds")
	java.util.List<Long> findUpvotedCommentIds(@Param("viewerId") long viewerId, @Param("commentIds") java.util.List<Long> commentIds);

	interface CommentCount {
		long getCommentId();
		long getCount();
	}
}
