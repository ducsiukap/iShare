package vn.ishare.user.repository;

import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import vn.ishare.user.entity.User;
import vn.ishare.user.dto.internal.UserAccessSnapshot;

public interface UserRepository extends JpaRepository<User, Long> {
    @Query("select new vn.ishare.user.dto.internal.CredentialSnapshot(u.id,u.password,u.status,(u.googleLink is not null)) from User u where u.email=:email")
    Optional<vn.ishare.user.dto.internal.CredentialSnapshot> snapshotForCredentials(@Param("email") String email);

    @Query("select u.id from User u where u.googleLink=:subject")
    Optional<Long> findIdByGoogleSubject(@Param("subject") String subject);

    @Query("select u.id from User u where u.email=:email")
    Optional<Long> findIdByCanonicalEmail(@Param("email") String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByUsernameIgnoreCaseAndIdNot(String username, long id);

    @Modifying
    @org.springframework.transaction.annotation.Transactional
    @Query(value = "CREATE UNIQUE INDEX IF NOT EXISTS uq_users_username_lower ON users (lower(username))", nativeQuery = true)
    void ensureUsernameUniqueness();

    @Modifying
    @org.springframework.transaction.annotation.Transactional
    @Query(value = "CREATE UNIQUE INDEX IF NOT EXISTS uq_users_email_lower ON users (lower(email))", nativeQuery = true)
    void ensureEmailUniqueness();

    @Query(value = "SELECT EXISTS (SELECT 1 FROM users WHERE email IS NOT NULL GROUP BY lower(email) HAVING count(*)>1) OR EXISTS (SELECT 1 FROM users WHERE username IS NOT NULL GROUP BY lower(username) HAVING count(*)>1)", nativeQuery = true)
    boolean hasDuplicateIdentities();

    @Query(value = "SELECT EXISTS (SELECT 1 FROM users WHERE email IS NOT NULL AND (email='' OR email<>lower(btrim(email))))", nativeQuery = true)
    boolean hasNonCanonicalEmail();

    @Query(value = "SELECT EXISTS (SELECT 1 FROM pg_index i JOIN pg_class c ON c.oid=i.indexrelid WHERE i.indrelid='users'::regclass AND c.relname=:name AND i.indisunique AND i.indisvalid AND i.indpred IS NULL AND i.indnkeyatts=1 AND pg_get_expr(i.indexprs,i.indrelid)=:expression)", nativeQuery = true)
    boolean identityIndexReady(@Param("name") String name, @Param("expression") String expression);

    @Query("select new vn.ishare.user.dto.internal.UserAccessSnapshot(u.id,u.role,u.status,u.verificationLevel) from User u where u.id=:id")
    Optional<UserAccessSnapshot> gateSnapshot(@Param("id") long id);

    @Query("select new vn.ishare.user.dto.response.UserSummary(u.id,u.username,u.displayName,u.role,u.status,p.avatar) from User u left join Profile p on p.user.id=u.id where u.id in :ids")
    java.util.List<vn.ishare.user.dto.response.UserSummary> summariesByIds(@Param("ids") java.util.Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id=:id")
    Optional<User> findByIdForUpdate(@Param("id") long id);
 @Query("select new vn.ishare.user.dto.response.SettingsPasswordView(u.email,(u.password is not null),(u.googleLink is not null)) from User u where u.id=:id")
 Optional<vn.ishare.user.dto.response.SettingsPasswordView> passwordSettings(@Param("id") long id);
 @Query("select u.email from User u where u.id=:id and u.status<>vn.ishare.user.enums.AccountStatus.DELETED")
 Optional<String> eventEmailAddress(@Param("id") long id);

 @Query("select new vn.ishare.user.dto.response.UserProfileSnapshot(u.id,u.username,u.displayName,p.avatar,p.bio,p.gradeLevel,u.createdAt,u.totalPoints,u.status) from User u left join Profile p on p.user.id=u.id where lower(u.username)=lower(:username)")
 Optional<vn.ishare.user.dto.response.UserProfileSnapshot> publicProfile(@Param("username") String username);
 @Query("select new vn.ishare.user.dto.response.UserProfileSnapshot(u.id,u.username,u.displayName,p.avatar,p.bio,p.gradeLevel,u.createdAt,u.totalPoints,u.status) from User u left join Profile p on p.user.id=u.id where u.id=:id")
 Optional<vn.ishare.user.dto.response.UserProfileSnapshot> publicProfileById(@Param("id") long id);
 @Query("select count(u.id) from User u where u.id in :ids and u.status=vn.ishare.user.enums.AccountStatus.ACTIVE")
 long countActiveProfileUsers(@Param("ids") java.util.Collection<Long> ids);

 @Query("select new vn.ishare.user.dto.internal.PresentationSnapshot(u.id,u.status,u.displayName,u.username,p.avatar) from User u left join Profile p on p.user.id=u.id where u.id in :ids")
 java.util.List<vn.ishare.user.dto.internal.PresentationSnapshot> presentationSnapshots(@Param("ids") java.util.Collection<Long> ids);

 @Query("select new vn.ishare.user.dto.internal.LifecycleCycle(u.id,u.deactivatedAt) from User u where u.status=vn.ishare.user.enums.AccountStatus.DEACTIVATED and u.id>:after and u.deactivatedAt<=:warningCutoff and u.deactivatedAt>:deletionCutoff and (u.deletionWarningQueuedFor is null or u.deletionWarningQueuedFor<>u.deactivatedAt) order by u.id")
 java.util.List<vn.ishare.user.dto.internal.LifecycleCycle> warningCandidates(@Param("after") long after,@Param("warningCutoff") java.time.Instant warningCutoff,@Param("deletionCutoff") java.time.Instant deletionCutoff,org.springframework.data.domain.Pageable page);
 @Query("select new vn.ishare.user.dto.internal.LifecycleCycle(u.id,u.deactivatedAt) from User u where u.status=vn.ishare.user.enums.AccountStatus.DEACTIVATED and u.id>:after and u.deactivatedAt<=:cutoff order by u.id")
 java.util.List<vn.ishare.user.dto.internal.LifecycleCycle> deletionCandidates(@Param("after") long after,@Param("cutoff") java.time.Instant cutoff,org.springframework.data.domain.Pageable page);
 @Query("select new vn.ishare.user.dto.internal.LifecycleSnapshot(u.status,u.deactivatedAt,u.deletionWarningQueuedFor,u.email) from User u where u.id=:id")
 Optional<vn.ishare.user.dto.internal.LifecycleSnapshot> lifecycleSnapshot(@Param("id") long id);

}
