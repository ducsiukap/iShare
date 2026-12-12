package vn.ishare.post.repository;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.post.entity.Poll;

public interface PollRepository extends JpaRepository<Poll, Long> {

	Optional<Poll> findByPostId(long postId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from Poll p where p.post.id = :postId")
	Optional<Poll> findByPostIdForUpdate(@Param("postId") long postId);

	@Query("""
		select p.post.id from Poll p
		where p.isClosed = false
		  and p.expiresAt <= :now
		  and p.post.id > :cursor
		order by p.post.id asc
		""")
	List<Long> findDuePostIds(@Param("now") Instant now, @Param("cursor") long cursor, Pageable pageable);
}
