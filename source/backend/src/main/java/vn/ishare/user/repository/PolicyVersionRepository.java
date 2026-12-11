package vn.ishare.user.repository;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import vn.ishare.user.entity.PolicyVersion;

public interface PolicyVersionRepository extends JpaRepository<PolicyVersion, Long> {
    interface PolicyIdentity {
        Long getId();
    }

    Optional<PolicyIdentity> findFirstByReleasedAtLessThanEqualOrderByReleasedAtDescIdDesc(Instant now);

    Optional<PolicyVersion> findTopByReleasedAtLessThanEqualOrderByReleasedAtDescIdDesc(Instant now);

    /**
     * A table lock also coordinates with deployment inserts, unlike a lock on the
     * old row.
     */
    @Modifying
    @Transactional(propagation = Propagation.MANDATORY)
    @Query(value = "LOCK TABLE policy_versions IN SHARE MODE", nativeQuery = true)
    void lockPublicationForRead();
}
