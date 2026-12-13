package vn.ishare.group.repository;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.group.entity.GroupMember;
import vn.ishare.group.enums.GroupRole;

public interface GroupMemberRepository extends JpaRepository<GroupMember, Long> {

	@Query("select m.role from GroupMember m where m.group.id = :groupId and m.user.id = :userId and m.leftAt is null")
	Optional<GroupRole> findActiveRole(@Param("groupId") long groupId, @Param("userId") long userId);

	@Query("select m from GroupMember m where m.group.id = :groupId and m.user.id = :userId and m.leftAt is null")
	Optional<GroupMember> findActiveMember(@Param("groupId") long groupId, @Param("userId") long userId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select m from GroupMember m where m.group.id = :groupId and m.user.id = :userId and m.leftAt is null")
	Optional<GroupMember> findActiveMemberForUpdate(@Param("groupId") long groupId, @Param("userId") long userId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select m from GroupMember m where m.group.id = :groupId and m.leftAt is null order by m.id asc")
	List<GroupMember> findActiveMembersForUpdate(@Param("groupId") long groupId);

	@Query("select m from GroupMember m where m.group.id = :groupId and m.leftAt is null order by m.id asc")
	List<GroupMember> findActiveMembers(@Param("groupId") long groupId);

	@Query("""
		select m from GroupMember m
		where m.group.id = :groupId and m.leftAt is null
		order by case m.role
			when vn.ishare.group.enums.GroupRole.OWNER then 0
			when vn.ishare.group.enums.GroupRole.GROUP_MOD then 1
			else 2 end asc,
			m.joinedAt asc,
			m.id asc
		""")
	List<GroupMember> pageActiveMembersFirst(@Param("groupId") long groupId, Pageable pageable);

	@Query("""
		select m from GroupMember m
		where m.group.id = :groupId and m.leftAt is null
		  and (
		    (case m.role
		      when vn.ishare.group.enums.GroupRole.OWNER then 0
		      when vn.ishare.group.enums.GroupRole.GROUP_MOD then 1
		      else 2 end) > :cursorRank
		    or (
		      (case m.role
		        when vn.ishare.group.enums.GroupRole.OWNER then 0
		        when vn.ishare.group.enums.GroupRole.GROUP_MOD then 1
		        else 2 end) = :cursorRank
		      and (m.joinedAt > :cursorJoinedAt or (m.joinedAt = :cursorJoinedAt and m.id > :cursorId))
		    )
		  )
		order by case m.role
			when vn.ishare.group.enums.GroupRole.OWNER then 0
			when vn.ishare.group.enums.GroupRole.GROUP_MOD then 1
			else 2 end asc,
			m.joinedAt asc,
			m.id asc
		""")
	List<GroupMember> pageActiveMembersAfter(
		@Param("groupId") long groupId,
		@Param("cursorRank") int cursorRank,
		@Param("cursorJoinedAt") Instant cursorJoinedAt,
		@Param("cursorId") long cursorId,
		Pageable pageable);

	@Query("select m.group.id, count(m.id) from GroupMember m where m.group.id in :groupIds and m.leftAt is null group by m.group.id")
	List<Object[]> countActiveByGroupIds(@Param("groupIds") Collection<Long> groupIds);

	@Query("select m.group.id, m.role from GroupMember m where m.group.id in :groupIds and m.user.id = :userId and m.leftAt is null")
	List<Object[]> findActiveRolesForViewer(@Param("groupIds") Collection<Long> groupIds, @Param("userId") long userId);

	@Query("select m.user.id from GroupMember m where m.group.id = :groupId and m.leftAt is null and m.role in (vn.ishare.group.enums.GroupRole.OWNER, vn.ishare.group.enums.GroupRole.GROUP_MOD)")
	List<Long> findActiveModeratorUserIds(@Param("groupId") long groupId);

	@Query("select m from GroupMember m where m.group.id = :groupId and m.leftAt is null and m.role in (vn.ishare.group.enums.GroupRole.OWNER, vn.ishare.group.enums.GroupRole.GROUP_MOD)")
	List<GroupMember> findActiveModerators(@Param("groupId") long groupId);

	@Query("select m.group.id from GroupMember m where m.user.id = :userId and m.role = vn.ishare.group.enums.GroupRole.OWNER and m.leftAt is null order by m.group.id asc")
	List<Long> findOwnedGroupIds(@Param("userId") long userId);

	@Query("select m.user.id from GroupMember m where m.group.id in :groupIds and m.leftAt is null")
	List<Long> findActiveMemberUserIdsInGroups(@Param("groupIds") Collection<Long> groupIds);
}
