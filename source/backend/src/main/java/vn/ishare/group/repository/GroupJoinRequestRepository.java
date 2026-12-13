package vn.ishare.group.repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.group.entity.GroupJoinRequest;

public interface GroupJoinRequestRepository extends JpaRepository<GroupJoinRequest, Long> {

	@Query("select r.id, r.requester.id from GroupJoinRequest r where r.group.id = :groupId and r.status = vn.ishare.group.enums.GroupJoinRequestStatus.PENDING order by r.id asc")
	List<Object[]> findPendingKeys(@Param("groupId") long groupId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from GroupJoinRequest r where r.group.id = :groupId and r.status = vn.ishare.group.enums.GroupJoinRequestStatus.PENDING order by r.id asc")
	List<GroupJoinRequest> findPendingForUpdate(@Param("groupId") long groupId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from GroupJoinRequest r where r.id = :requestId and r.group.id = :groupId")
	Optional<GroupJoinRequest> findByIdAndGroupForUpdate(@Param("requestId") long requestId, @Param("groupId") long groupId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from GroupJoinRequest r where r.group.id = :groupId and r.requester.id = :requesterId and r.status = vn.ishare.group.enums.GroupJoinRequestStatus.PENDING")
	Optional<GroupJoinRequest> findPendingForUserForUpdate(@Param("groupId") long groupId, @Param("requesterId") long requesterId);

	@Query("select r.id from GroupJoinRequest r where r.group.id = :groupId and r.requester.id = :requesterId and r.status = vn.ishare.group.enums.GroupJoinRequestStatus.PENDING")
	Optional<Long> findPendingIdForUser(@Param("groupId") long groupId, @Param("requesterId") long requesterId);

	@Query("select count(r.id) > 0 from GroupJoinRequest r where r.group.id = :groupId and r.requester.id = :requesterId and r.status = vn.ishare.group.enums.GroupJoinRequestStatus.PENDING")
	boolean existsPendingForUser(@Param("groupId") long groupId, @Param("requesterId") long requesterId);

	@Query("select count(r.id) > 0 from GroupJoinRequest r where r.group.id = :groupId and r.requester.id = :requesterId")
	boolean hasRequesterHistory(@Param("groupId") long groupId, @Param("requesterId") long requesterId);

	@Query("select r from GroupJoinRequest r where r.group.id = :groupId and r.status = vn.ishare.group.enums.GroupJoinRequestStatus.PENDING order by r.id asc")
	List<GroupJoinRequest> pagePendingFirst(@Param("groupId") long groupId, Pageable pageable);

	@Query("select r from GroupJoinRequest r where r.group.id = :groupId and r.status = vn.ishare.group.enums.GroupJoinRequestStatus.PENDING and r.id > :cursorId order by r.id asc")
	List<GroupJoinRequest> pagePendingAfter(@Param("groupId") long groupId, @Param("cursorId") long cursorId, Pageable pageable);
}
