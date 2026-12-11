package vn.ishare.group.repository;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import vn.ishare.group.entity.Group;
public interface GroupLifecycleRepository extends JpaRepository<Group,Long> {
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select g from Group g where g.id=:id") Optional<Group> lock(@Param("id") long id);
}
