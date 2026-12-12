package vn.ishare.chat.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.chat.dto.internal.MessageRow;
import vn.ishare.chat.entity.Message;
import vn.ishare.common.util.pagination.Cursors;

public interface MessageRepository extends JpaRepository<Message, Long> {
	Instant FAR_FUTURE = Instant.parse("9999-12-31T00:00:00Z");

	/**
	 * Messages newest first by {@code (sentAt, id)}. {@code cutoff} limits a former member to messages sent
	 * before leaving (BR-M16-27); a null cutoff or cursor means no limit.
	 */
	default List<MessageRow> findHistoryPage(long conversationId, @Nullable Instant cutoff,
		Cursors.@Nullable Position cursor, int limit) {
		return findHistoryRows(conversationId, cutoff == null ? FAR_FUTURE : cutoff,
			cursor == null ? FAR_FUTURE : cursor.time(), cursor == null ? Long.MAX_VALUE : cursor.id(),
			PageRequest.of(0, limit));
	}

	@Query("""
		select new vn.ishare.chat.dto.internal.MessageRow(
			m.id, m.conversation.id, m.content, m.sentAt, m.isRecalled,
			s.id, s.username, s.displayName, p.avatar, s.status)
		from Message m join m.sender s left join s.profile p
		where m.conversation.id = :conversationId and m.sentAt < :cutoff
		  and (m.sentAt < :cursorTime or (m.sentAt = :cursorTime and m.id < :cursorId))
		order by m.sentAt desc, m.id desc
		""")
	List<MessageRow> findHistoryRows(@Param("conversationId") long conversationId, @Param("cutoff") Instant cutoff,
		@Param("cursorTime") Instant cursorTime, @Param("cursorId") long cursorId, Pageable page);

	@Query("select m from Message m where m.id = :id and m.conversation.id = :conversationId")
	Optional<Message> findByIdAndConversationId(@Param("id") long id, @Param("conversationId") long conversationId);

	/** Messages the sender wrote in the conversation strictly after {@code windowStart} (BR-M16-09). */
	@Query("""
		select count(m) from Message m
		where m.conversation.id = :conversationId and m.sender.id = :senderId and m.sentAt > :windowStart
		""")
	long countRecentBySenderInConversation(@Param("conversationId") long conversationId,
		@Param("senderId") long senderId, @Param("windowStart") Instant windowStart);

	/** The oldest message inside the window: the window slides past it first. */
	@Query("""
		select min(m.sentAt) from Message m
		where m.conversation.id = :conversationId and m.sender.id = :senderId and m.sentAt > :windowStart
		""")
	Optional<Instant> findOldestSentAtAfter(@Param("conversationId") long conversationId,
		@Param("senderId") long senderId, @Param("windowStart") Instant windowStart);
}
