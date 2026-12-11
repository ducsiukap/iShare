package vn.ishare.user.repository;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ishare.user.entity.ReactivationCode;
public interface ReactivationCodeRepository extends JpaRepository<ReactivationCode,Long> {
 @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
 Optional<ReactivationCode> findFirstByUser_IdOrderBySentAtDescIdDesc(long userId);
 List<ReactivationCode> findAllByUser_Id(long userId);
}
