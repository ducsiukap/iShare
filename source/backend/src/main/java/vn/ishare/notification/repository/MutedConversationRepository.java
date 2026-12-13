package vn.ishare.notification.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.notification.entity.MutedConversation;

public interface MutedConversationRepository extends JpaRepository<MutedConversation, Long> {

	@Query("select count(mc) > 0 from MutedConversation mc where mc.user.id = :userId and mc.conversation.id = :conversationId")
	boolean isMuted(@Param("userId") long userId, @Param("conversationId") long conversationId);

	@Query("select mc.conversation.id from MutedConversation mc where mc.user.id = :userId")
	List<Long> findMutedConversationIds(@Param("userId") long userId);

	Optional<MutedConversation> findByUserIdAndConversationId(long userId, long conversationId);

	boolean existsByUserIdAndConversationId(long userId, long conversationId);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from MutedConversation m where m.user.id = :userId and m.conversation.id = :conversationId")
	long deleteByUserIdAndConversationId(@Param("userId") long userId, @Param("conversationId") long conversationId);
}
