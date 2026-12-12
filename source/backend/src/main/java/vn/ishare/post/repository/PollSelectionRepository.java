package vn.ishare.post.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.post.entity.PollSelection;

public interface PollSelectionRepository extends JpaRepository<PollSelection, Long> {

	@Query("""
		select s.pollOption.id from PollSelection s
		where s.pollOption.poll.id = :pollId and s.voter.id = :voterId
		order by s.pollOption.id asc
		""")
	List<Long> findOwnOptionIds(@Param("pollId") long pollId, @Param("voterId") long voterId);

	@Query("""
		select o.id as optionId, count(s.id) as count
		from PollOption o
		left join PollSelection s on s.pollOption.id = o.id
		where o.poll.id = :pollId
		group by o.id
		order by o.id asc
		""")
	List<OptionCount> countByOptionForPoll(@Param("pollId") long pollId);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("""
		delete from PollSelection s
		where s.voter.id = :voterId
		  and s.pollOption.id in (select o.id from PollOption o where o.poll.id = :pollId)
		""")
	int deleteOwnForPoll(@Param("pollId") long pollId, @Param("voterId") long voterId);

	@Query("select distinct s.voter.id from PollSelection s where s.pollOption.poll.id = :pollId")
	List<Long> findDistinctVoterIdsByPollId(@Param("pollId") long pollId);

	interface OptionCount {
		long getOptionId();
		long getCount();
	}
}
