package vn.ishare.user.repository;
import java.util.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import vn.ishare.user.entity.AvatarAsset;
public interface AvatarAssetRepository extends JpaRepository<AvatarAsset,Long> {
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select a from AvatarAsset a where a.id=:id") Optional<AvatarAsset> lock(@Param("id") long id);
 @Query("select a.userId from AvatarAsset a where a.id=:id") Optional<Long> owner(@Param("id") long id);
 @Query("select a.id from AvatarAsset a where a.id>:after order by a.id") List<Long> inventory(@Param("after") long after,Pageable page);
 boolean existsByUserIdAndStateIn(long userId,Collection<String> states);
 java.util.List<AvatarAsset> findByUserId(long id);
 java.util.List<AvatarAsset> findByCleanupPlanId(long id);

}
