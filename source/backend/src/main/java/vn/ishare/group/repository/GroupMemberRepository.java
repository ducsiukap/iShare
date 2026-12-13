package vn.ishare.group.repository;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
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

	@Query("select m.group.id, count(m.id) from GroupMember m where m.group.id in :groupIds and m.leftAt is null group by m.group.id")
	List<Object[]> countActiveByGroupIds(@Param("groupIds") Collection<Long> groupIds);

	@Query("select m.group.id, m.role from GroupMember m where m.group.id in :groupIds and m.user.id = :userId and m.leftAt is null")
	List<Object[]> findActiveRolesForViewer(@Param("groupIds") Collection<Long> groupIds, @Param("userId") long userId);

	@Query("select m.user.id from GroupMember m where m.group.id = :groupId and m.leftAt is null and m.role in (vn.ishare.group.enums.GroupRole.OWNER, vn.ishare.group.enums.GroupRole.GROUP_MOD)")
	List<Long> findActiveModeratorUserIds(@Param("groupId") long groupId);
}
