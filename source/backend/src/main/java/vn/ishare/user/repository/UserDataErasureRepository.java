package vn.ishare.user.repository;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import vn.ishare.user.entity.User;
public interface UserDataErasureRepository extends JpaRepository<User,Long> {
 @Modifying(flushAutomatically=true) @Query("delete from MagicLink m where m.user.id=:id") int magicLinks(@Param("id") long id);
 @Modifying(flushAutomatically=true) @Query("delete from ReactivationCode c where c.user.id=:id") int reactivationCodes(@Param("id") long id);
 @Modifying(flushAutomatically=true) @Query("delete from PolicyConsent c where c.user.id=:id") int consents(@Param("id") long id);
 @Modifying(flushAutomatically=true) @Query("delete from RefreshTokenHistory h where h.userSnapshotId=:id") int refreshHistory(@Param("id") long id);
 @Modifying(flushAutomatically=true) @Query("delete from Profile p where p.user.id=:id") int profile(@Param("id") long id);
}
