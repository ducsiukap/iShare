package vn.ishare.group.repository;
import java.util.List;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import vn.ishare.group.entity.GroupMember;
public interface GroupLifecycleMemberRepository extends JpaRepository<GroupMember,Long> {
 @Query("select m.group.id from GroupMember m where m.user.id=:userId and m.role=vn.ishare.group.enums.GroupRole.OWNER and m.leftAt is null order by m.group.id") List<Long> owned(@Param("userId") long userId);
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select m from GroupMember m where m.group.id=:groupId and m.leftAt is null order by m.id") List<GroupMember> lockMembers(@Param("groupId") long groupId);
}
