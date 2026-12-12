package vn.ishare.chat.repository;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.chat.dto.internal.ActiveRecipientRow;
import vn.ishare.chat.dto.internal.InboxRow;
import vn.ishare.chat.dto.internal.PartnerRow;
import vn.ishare.chat.dto.internal.ReaderRow;
import vn.ishare.chat.entity.ConversationMember;
import vn.ishare.common.util.pagination.Cursors;
import vn.ishare.user.enums.AccountStatus;

/**
 * Reads of User and Profile are read-only projections (name, avatar, account status) as drawn in the
 * M16 design; this repository never writes them.
 */
public interface ConversationMemberRepository extends JpaRepository<ConversationMember, Long> {
	/** Sort key of a group that has no message yet: such groups come after every conversation with a message. */
	Instant NO_MESSAGE_TIME = Instant.EPOCH;
	Instant FAR_FUTURE = Instant.parse("9999-12-31T00:00:00Z");

	/**
	 * One page of the viewer's inbox, newest message first, ties by conversation id (GAP-SC-M16-002).
	 * A former member sees only messages sent before leaving; an empty 1-1 is not listed (FR-M16-03.07).
	 * The cursor carries the sort time ({@link #NO_MESSAGE_TIME} for a group without message) and the
	 * conversation id of the last row of the previous page.
	 */
	default List<InboxRow> findInboxPage(long userId, Cursors.@Nullable Position cursor, int limit) {
		return findInboxRows(userId, NO_MESSAGE_TIME,
			cursor == null ? FAR_FUTURE : cursor.time(),
			cursor == null ? Long.MAX_VALUE : cursor.id(),
			PageRequest.of(0, limit));
	}

	@Query("""
		select new vn.ishare.chat.dto.internal.InboxRow(
			c.id, c.type, c.name, m.status, m.lastReadMessage.id,
			lm.id, lm.content, lm.sentAt, lm.isRecalled, lm.sender.id,
			pu.id, pu.username, pu.displayName, pp.avatar, pu.status)
		from ConversationMember m
		join m.conversation c
		left join Message lm on lm.id = (
			select max(x.id) from Message x
			where x.conversation = c and (m.leftAt is null or x.sentAt < m.leftAt))
		left join ConversationMember pm on pm.conversation = c
			and c.type = vn.ishare.chat.enums.ConversationType.DIRECT and pm.user.id <> :userId
		left join pm.user pu
		left join pu.profile pp
		where m.user.id = :userId
		  and (c.type = vn.ishare.chat.enums.ConversationType.GROUP or lm.id is not null)
		  and (coalesce(lm.sentAt, :noMessageTime) < :cursorTime
		       or (coalesce(lm.sentAt, :noMessageTime) = :cursorTime and c.id < :cursorId))
		order by coalesce(lm.sentAt, :noMessageTime) desc, c.id desc
		""")
	List<InboxRow> findInboxRows(@Param("userId") long userId, @Param("noMessageTime") Instant noMessageTime,
		@Param("cursorTime") Instant cursorTime, @Param("cursorId") long cursorId, Pageable page);

	@Query("select m from ConversationMember m where m.conversation.id = :conversationId and m.user.id = :userId")
	Optional<ConversationMember> findByConversationIdAndUserId(@Param("conversationId") long conversationId,
		@Param("userId") long userId);

	/**
	 * Locks only the viewer's own member row, so two tabs of one user are serialized without blocking the
	 * other members of a group. The conversation is loaded lazily afterwards.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select m from ConversationMember m where m.conversation.id = :conversationId and m.user.id = :userId")
	Optional<ConversationMember> findByConversationIdAndUserIdForUpdate(@Param("conversationId") long conversationId,
		@Param("userId") long userId);

	@Query("""
		select new vn.ishare.chat.dto.internal.PartnerRow(u.id, u.username, u.displayName, p.avatar, u.status)
		from ConversationMember m join m.user u left join u.profile p
		where m.conversation.id = :conversationId and u.id <> :viewerId
		""")
	Optional<PartnerRow> findDirectPartner(@Param("conversationId") long conversationId,
		@Param("viewerId") long viewerId);

	@Query("""
		select count(m) from ConversationMember m
		where m.conversation.id = :conversationId and m.status = vn.ishare.chat.enums.ConversationMemberStatus.ACTIVE
		""")
	long countActiveMembers(@Param("conversationId") long conversationId);

	@Query("""
		select u.status from ConversationMember m join m.user u
		where m.conversation.id = :conversationId and u.id <> :senderId
		""")
	Optional<AccountStatus> findDirectPartnerStatus(@Param("conversationId") long conversationId,
		@Param("senderId") long senderId);

	@Query("""
		select new vn.ishare.chat.dto.internal.ActiveRecipientRow(u.id, u.status)
		from ConversationMember m join m.user u
		where m.conversation.id = :conversationId
		  and m.status = vn.ishare.chat.enums.ConversationMemberStatus.ACTIVE
		order by u.id
		""")
	List<ActiveRecipientRow> findActiveRecipients(@Param("conversationId") long conversationId);

	/** Members (not in {@code excludedUserIds}) whose read marker reaches {@code messageId}. */
	@Query("""
		select new vn.ishare.chat.dto.internal.ReaderRow(u.id, u.username, u.displayName, p.avatar, u.status)
		from ConversationMember m join m.user u left join u.profile p
		where m.conversation.id = :conversationId
		  and m.status = vn.ishare.chat.enums.ConversationMemberStatus.ACTIVE
		  and m.lastReadMessage.id >= :messageId
		  and u.id not in :excludedUserIds
		order by u.id
		""")
	List<ReaderRow> findReaders(@Param("conversationId") long conversationId, @Param("messageId") long messageId,
		@Param("excludedUserIds") Collection<Long> excludedUserIds);

	/** Conversations holding a message the user has not read yet (FR-M16-07.10); a former member counts only messages before leaving. */
	@Query("""
		select count(m) from ConversationMember m
		where m.user.id = :userId
		  and exists (
			select 1 from Message x
			where x.conversation = m.conversation and x.sender.id <> :userId
			  and x.id > coalesce(m.lastReadMessage.id, 0L)
			  and (m.leftAt is null or x.sentAt < m.leftAt))
		""")
	long countUnreadConversations(@Param("userId") long userId);
}
