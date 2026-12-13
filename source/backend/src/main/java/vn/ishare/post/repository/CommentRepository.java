package vn.ishare.post.repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.post.entity.Comment;

public interface CommentRepository extends JpaRepository<Comment, Long> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from Comment c where c.id = :id")
	Optional<Comment> findByIdForUpdate(@Param("id") long id);

	@Query("""
		select c from Comment c
		where c.post.id = :postId
			and c.parentComment is null
			and c.isRemovedFromGroup = false
			and c.modState = vn.ishare.post.enums.CommentModState.NORMAL
			and (c.deletedAt is null or exists (
				select r.id from Comment r
				where r.parentComment = c
					and r.deletedAt is null
					and r.modState = vn.ishare.post.enums.CommentModState.NORMAL
			))
		order by c.publishedAt asc, c.id asc
		""")
	List<Comment> findVisibleRootsOldest(@Param("postId") long postId, Pageable pageable);

	@Query("""
		select c from Comment c
		where c.post.id = :postId
			and c.parentComment is null
			and c.isRemovedFromGroup = false
			and c.modState = vn.ishare.post.enums.CommentModState.NORMAL
			and (c.deletedAt is null or exists (
				select r.id from Comment r
				where r.parentComment = c
					and r.deletedAt is null
					and r.modState = vn.ishare.post.enums.CommentModState.NORMAL
			))
		order by c.publishedAt desc, c.id desc
		""")
	List<Comment> findVisibleRootsNewest(@Param("postId") long postId, Pageable pageable);

	@Query("""
		select c from Comment c
		where c.post.id = :postId
			and c.parentComment is null
			and c.isRemovedFromGroup = false
			and c.modState = vn.ishare.post.enums.CommentModState.NORMAL
			and (c.deletedAt is null or exists (
				select r.id from Comment r
				where r.parentComment = c
					and r.deletedAt is null
					and r.modState = vn.ishare.post.enums.CommentModState.NORMAL
			))
		order by (select count(u.id) from Upvote u where u.comment = c) desc,
			c.publishedAt desc, c.id desc
		""")
	List<Comment> findVisibleRootsTop(@Param("postId") long postId, Pageable pageable);

	@Query("""
		select c from Comment c
		where c.parentComment.id in :parentIds
			and c.deletedAt is null
			and c.isRemovedFromGroup = false
			and c.modState = vn.ishare.post.enums.CommentModState.NORMAL
		order by c.publishedAt asc, c.id asc
		""")
	List<Comment> findLiveReplies(@Param("parentIds") List<Long> parentIds);

	@Query("""
		select case when count(c.id) > 0 then true else false end from Comment c
		where c.parentComment.id = :parentId
			and c.deletedAt is null
			and c.modState = vn.ishare.post.enums.CommentModState.NORMAL
		""")
	boolean hasLiveReplies(@Param("parentId") long parentId);

	@Query("""
		select c from Comment c
		join fetch c.post p
		join fetch c.author a
		where c.scannedAt is null
			and c.deletedAt is null
			and c.modState = vn.ishare.post.enums.CommentModState.NORMAL
			and a.role <> vn.ishare.user.enums.UserRole.ADMIN
			and p.publishState = vn.ishare.post.enums.PublishState.PUBLISHED
			and p.modState = vn.ishare.post.enums.ModState.NORMAL
		order by c.publishedAt asc, c.id asc
		""")
	List<Comment> findUnscannedForScan(Pageable pageable);

	@Query("""
		select count(c.id) from Comment c
		where c.post.id = :postId
			and c.deletedAt is null
			and c.modState = vn.ishare.post.enums.CommentModState.NORMAL
		""")
	long countLiveForPost(@Param("postId") long postId);
}
