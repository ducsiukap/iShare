package vn.ishare.group.repository;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.group.entity.Group;

public interface GroupRepository extends JpaRepository<Group, Long> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select g from Group g where g.id = :id")
	Optional<Group> findByIdForUpdate(@Param("id") long id);

	@Query("""
		select count(g.id) from Group g
		where g.creator.id = :creatorId
		  and g.createdAt > :fromExclusive
		  and g.createdAt <= :toInclusive
		""")
	long countCreatedInWindow(
		@Param("creatorId") long creatorId,
		@Param("fromExclusive") Instant fromExclusive,
		@Param("toInclusive") Instant toInclusive);

	@Query("""
		select min(g.createdAt) from Group g
		where g.creator.id = :creatorId
		  and g.createdAt > :fromExclusive
		  and g.createdAt <= :toInclusive
		""")
	Optional<Instant> oldestCreatedInWindow(
		@Param("creatorId") long creatorId,
		@Param("fromExclusive") Instant fromExclusive,
		@Param("toInclusive") Instant toInclusive);

	boolean existsByInviteLink(String inviteLink);

	Optional<Group> findByInviteLink(String inviteLink);

	@Query("""
		select g from Group g
		where g.isDeleted = false
		  and g.modState <> vn.ishare.group.enums.GroupModState.HIDDEN
		  and g.privacy = vn.ishare.group.enums.GroupPrivacy.PUBLIC
		order by g.createdAt desc, g.id desc
		""")
	List<Group> visiblePublicFirstPage(Pageable pageable);

	@Query("""
		select g from Group g
		where g.isDeleted = false
		  and g.modState <> vn.ishare.group.enums.GroupModState.HIDDEN
		  and g.privacy = vn.ishare.group.enums.GroupPrivacy.PUBLIC
		  and (g.createdAt < :cursorTime or (g.createdAt = :cursorTime and g.id < :cursorId))
		order by g.createdAt desc, g.id desc
		""")
	List<Group> visiblePublicAfterCursor(
		@Param("cursorTime") Instant cursorTime,
		@Param("cursorId") long cursorId,
		Pageable pageable);

	@Query("""
		select g from Group g
		where g.isDeleted = false
		  and g.modState <> vn.ishare.group.enums.GroupModState.HIDDEN
		  and (
		    g.privacy = vn.ishare.group.enums.GroupPrivacy.PUBLIC
		    or exists (
		      select 1 from GroupMember gm
		      where gm.group.id = g.id and gm.user.id = :viewerId and gm.leftAt is null
		    )
		  )
		order by g.createdAt desc, g.id desc
		""")
	List<Group> visibleForViewerFirstPage(@Param("viewerId") long viewerId, Pageable pageable);

	@Query("""
		select g from Group g
		where g.isDeleted = false
		  and g.modState <> vn.ishare.group.enums.GroupModState.HIDDEN
		  and (
		    g.privacy = vn.ishare.group.enums.GroupPrivacy.PUBLIC
		    or exists (
		      select 1 from GroupMember gm
		      where gm.group.id = g.id and gm.user.id = :viewerId and gm.leftAt is null
		    )
		  )
		  and (g.createdAt < :cursorTime or (g.createdAt = :cursorTime and g.id < :cursorId))
		order by g.createdAt desc, g.id desc
		""")
	List<Group> visibleForViewerAfterCursor(
		@Param("viewerId") long viewerId,
		@Param("cursorTime") Instant cursorTime,
		@Param("cursorId") long cursorId,
		Pageable pageable);
}
