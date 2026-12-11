package vn.ishare.user.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ishare.user.entity.PolicyConsent;

public interface PolicyConsentRepository extends JpaRepository<PolicyConsent, Long> {
    @org.springframework.data.jpa.repository.Query("select c.user.id from PolicyConsent c where c.policyVersion.id=:policy and c.user.id in :users")
    java.util.List<Long> consentedUserIds(@org.springframework.data.repository.query.Param("policy") long policy,
            @org.springframework.data.repository.query.Param("users") java.util.Set<Long> users);

    boolean existsByUser_IdAndPolicyVersion_Id(long userId, long policyVersionId);
}
