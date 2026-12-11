package vn.ishare.user.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import vn.ishare.user.entity.MagicLink;
import vn.ishare.user.enums.MagicLinkPurpose;

public interface MagicLinkRepository extends JpaRepository<MagicLink, Long> {
    interface Locator {
        Long getId();

        Long getUserId();
    }

    @Query("select m.id as id,m.user.id as userId from MagicLink m where m.token=:hash and m.purpose=:purpose")
    Optional<Locator> locate(@Param("hash") String hash, @Param("purpose") MagicLinkPurpose purpose);

    Optional<MagicLink> findByIdAndUser_Id(long id, long userId);

    Optional<MagicLink> findFirstByUser_IdAndPurposeOrderBySentAtDescIdDesc(long userId, MagicLinkPurpose purpose);
}
