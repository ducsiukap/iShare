package vn.ishare.chat.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.chat.entity.Conversation;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

	/** The one 1-1 conversation of two users, whatever the status of its members (FR-M16-01.05). */
	@Query("""
		select c.id from Conversation c
		where c.type = vn.ishare.chat.enums.ConversationType.DIRECT
		  and exists (select 1 from ConversationMember m1 where m1.conversation = c and m1.user.id = :firstUserId)
		  and exists (select 1 from ConversationMember m2 where m2.conversation = c and m2.user.id = :secondUserId)
		""")
	Optional<Long> findDirectConversationId(@Param("firstUserId") long firstUserId,
		@Param("secondUserId") long secondUserId);

	/**
	 * Transaction-scoped advisory lock: two requests that open the same pair at once are serialized, so
	 * only one creates the conversation. A key collision between pairs only costs a short wait.
	 */
	@Query(value = "select 1 from (select pg_advisory_xact_lock(:lockKey)) as locked", nativeQuery = true)
	int lockKey(@Param("lockKey") long lockKey);
}
