package vn.ishare.group.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.group.entity.GroupJoinBlock;

public interface GroupJoinBlockRepository extends JpaRepository<GroupJoinBlock, Long> {

	@Query("select count(b.id) > 0 from GroupJoinBlock b where b.group.id = :groupId and b.blockedUser.id = :userId")
	boolean existsBlock(@Param("groupId") long groupId, @Param("userId") long userId);

	@Query("select b from GroupJoinBlock b where b.group.id = :groupId and b.blockedUser.id = :userId")
	Optional<GroupJoinBlock> findByGroupAndUser(@Param("groupId") long groupId, @Param("userId") long userId);
}
