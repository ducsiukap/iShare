package vn.ishare.post.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.post.entity.PollOption;

public interface PollOptionRepository extends JpaRepository<PollOption, Long> {

	List<PollOption> findByPollIdOrderByIdAsc(long pollId);

	@Query("select count(o) from PollOption o where o.poll.id = :pollId")
	int countByPollId(@Param("pollId") long pollId);
}
