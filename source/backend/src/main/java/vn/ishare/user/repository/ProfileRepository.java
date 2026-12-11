package vn.ishare.user.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import vn.ishare.user.entity.Profile;

public interface ProfileRepository extends JpaRepository<Profile, Long> {
    Optional<Profile> findByUser_Id(long userId);

    @Query("select p.avatar from Profile p where p.user.id=:userId")
    Optional<String> avatarByUserId(@Param("userId") long userId);
 @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
 @Query("select p from Profile p where p.user.id=:id")
 Optional<Profile> lockForUser(@Param("id") long userId);

}
