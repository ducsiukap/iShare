package vn.ishare.group.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.group.entity.GroupJoinBlock;

public interface GroupJoinBlockRepository extends JpaRepository<GroupJoinBlock, Long> {

	@Query("select count(b.id) > 0 from GroupJoinBlock b where b.group.id = :groupId and b.blockedUser.id = :userId")
	boolean existsBlock(@Param("groupId") long groupId, @Param("userId") long userId);

	@Query("select b from GroupJoinBlock b where b.group.id = :groupId and b.blockedUser.id = :userId")
	Optional<GroupJoinBlock> findByGroupAndUser(@Param("groupId") long groupId, @Param("userId") long userId);

	@Query("select b from GroupJoinBlock b where b.group.id = :groupId order by b.id asc")
	List<GroupJoinBlock> pageFirst(@Param("groupId") long groupId, Pageable pageable);

	@Query("select b from GroupJoinBlock b where b.group.id = :groupId and b.id > :cursorId order by b.id asc")
	List<GroupJoinBlock> pageAfter(@Param("groupId") long groupId, @Param("cursorId") long cursorId, Pageable pageable);
}
