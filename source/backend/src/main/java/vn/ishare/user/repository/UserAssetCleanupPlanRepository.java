package vn.ishare.user.repository;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ishare.user.entity.UserAssetCleanupPlan;
public interface UserAssetCleanupPlanRepository extends JpaRepository<UserAssetCleanupPlan,Long> {Optional<UserAssetCleanupPlan> findByUserId(long id);
 @org.springframework.data.jpa.repository.Query("select p from UserAssetCleanupPlan p where p.id>:after order by p.id") java.util.List<UserAssetCleanupPlan> inventory(@org.springframework.data.repository.query.Param("after") long after,org.springframework.data.domain.Pageable page);}
