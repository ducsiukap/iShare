package vn.ishare.user.service.impl;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.TransactionTemplate;
import vn.ishare.common.config.properties.JwtProperties;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.exception.*;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.user.dto.internal.*;
import vn.ishare.user.dto.response.*;
import vn.ishare.user.entity.*;
import vn.ishare.user.repository.*;
import vn.ishare.user.security.TokenHasher;
import vn.ishare.user.service.interfaces.*;
import vn.ishare.user.mapper.SessionUserMapper;

/**
 * All writes serialize on User before Session. Refresh's committed replay
 * rejection is intentional.
 */
@Service
public class SessionServiceImpl implements SessionService {
    private final UserRepository users;
    private final LoginSessionRepository sessions;
    private final RefreshTokenHistoryRepository history;
    private final ProfileRepository profiles;
    private final PolicyVersionRepository policies;
    private final PolicyConsentRepository consents;
    private final UserRestrictionService restrictions;
    private final FeatureSwitchService switches;
    private final AccessDecisionService decisions;
    private final AccessTokenService tokens;
    private final TokenHasher hasher;
    private final JwtProperties properties;
    private final Clock clock;
    private final TransactionTemplate tx;
    private final SessionUserMapper mapper;

    public SessionServiceImpl(UserRepository users, LoginSessionRepository sessions,
            RefreshTokenHistoryRepository history,
            ProfileRepository profiles, PolicyVersionRepository policies, PolicyConsentRepository consents,
            UserRestrictionService restrictions, FeatureSwitchService switches, AccessDecisionService decisions,
            AccessTokenService tokens, TokenHasher hasher, JwtProperties properties, Clock clock,
            PlatformTransactionManager manager,
            SessionUserMapper mapper) {
        this.users = users;
        this.sessions = sessions;
        this.history = history;
        this.profiles = profiles;
        this.policies = policies;
        this.consents = consents;
        this.restrictions = restrictions;
        this.switches = switches;
        this.decisions = decisions;
        this.tokens = tokens;
        this.hasher = hasher;
        this.properties = properties;
        this.clock = clock;
        this.tx = new TransactionTemplate(manager);
        this.mapper = mapper;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public IssuedSession issue(User user, String device, Instant workflowTime) {
        Objects.requireNonNull(workflowTime);
        User locked = users.findByIdForUpdate(Objects.requireNonNull(user.getId()))
                .orElseThrow(SessionServiceImpl::unauthorized);
        Instant now = clock.instant(); // Lifetimes use fresh server time after any lock wait.
        access(locked, now);
        String raw = hasher.newOpaqueToken();
        var row = new LoginSession(Objects.requireNonNull(device), expiry(now, properties.accessTokenTtl()),
                hasher.hash(raw),
                expiry(now, properties.refreshTokenTtl()), locked);
        sessions.saveAndFlush(row);
        var signed = tokens.issue(locked.getId(), locked.getRole(), row.getId(), now);
        return new IssuedSession(row.getId(), raw, row.getRefreshExpiresAt(), signed);
    }

    @Override
    @Transactional(propagation = Propagation.NEVER)
    public AuthView refresh(String rawRefresh) {
        if (rawRefresh == null || !rawRefresh.matches("[A-Za-z0-9_-]{43}"))
            throw unauthorized();
        String hash = hasher.hash(rawRefresh);
        SessionLocator locator = sessions.locateByRefreshHash(hash).or(() -> history.findByTokenHash(hash)
                .map(proof -> new SessionLocator(proof.getUserSnapshotId(), proof.getSourceSid())))
                .orElseThrow(SessionServiceImpl::unauthorized);
        AuthView result = tx.execute(status -> {
            User user = users.findByIdForUpdate(locator.userId()).orElseThrow(SessionServiceImpl::unauthorized);
            var owned = sessions.lockOwned(locator.sid(), locator.userId());
            if (owned.isEmpty())
                return null;
            var row = owned.orElseThrow();
            Instant now = clock.instant();
            if (!row.getRefreshToken().equals(hash)) {
                boolean known = history.findByTokenHash(hash)
                        .filter(p -> p.getSourceSid() == locator.sid() && p.getUserSnapshotId() == locator.userId())
                        .isPresent();
                if (known) {
                    sessions.delete(row);
                    sessions.flush();
                    user.forgetDeletedLoginSessions(List.of(locator.sid()));
                }
                return null; // Do not throw here: revocation must COMMIT before the public401.
            }
            if (!row.getRefreshExpiresAt().isAfter(now))
                return null;
            AccessView view = access(user, now); // State/maintenance is disclosed only after validating current proof.
            history.save(new RefreshTokenHistory(hash, locator.userId(), locator.sid(), now));
            String next = hasher.newOpaqueToken();
            row.rotateRefresh(hasher.hash(next), expiry(now, properties.accessTokenTtl()),
                    expiry(now, properties.refreshTokenTtl()));
            var signed = tokens.issue(user.getId(), user.getRole(), row.getId(), now);
            return auth(user, view, new IssuedSession(row.getId(), next, row.getRefreshExpiresAt(), signed));
        });
        if (result == null)
            throw unauthorized();
        return result;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public AuthView issueAndMap(User user, String device, Instant workflowTime) {
        var issued = issue(user, device, workflowTime);
        return auth(user, access(user, clock.instant()), issued);
    }

    @Override
    @Transactional(readOnly = true)
    public SessionSnapshot snapshot(CurrentUser actor) {
        Instant now = clock.instant();
        var user = users.findById(actor.userId()).orElseThrow(SessionServiceImpl::unauthorized);
        if (!sessions.existsByIdAndUser_IdAndAccessExpiresAtAfter(actor.sid(), actor.userId(), now))
            throw unauthorized();
        return new SessionSnapshot(mapper.map(user, profiles.avatarByUserId(user.getId()).orElse(null)),
                access(user, now));
    }

    /**
     * Trusted User-owner write boundary; always re-read under the same User lock.
     */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public AccessView accessForLockedUser(User user) {
        var locked = users.findByIdForUpdate(Objects.requireNonNull(user.getId()))
                .orElseThrow(SessionServiceImpl::unauthorized);
        return access(locked, clock.instant());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public List<Long> revokeAll(long userId) {
        var user = users.findByIdForUpdate(userId).orElseThrow(SessionServiceImpl::unauthorized);
        var rows = sessions.lockAllOwned(userId);
        var ids = rows.stream().map(LoginSession::getId).toList();
        sessions.deleteAll(rows);
        sessions.flush();
        user.forgetDeletedLoginSessions(ids);
        return ids;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void requireUsable(CurrentUser actor, Instant workflowTime) {
        Objects.requireNonNull(workflowTime);
        users.findByIdForUpdate(actor.userId()).orElseThrow(SessionServiceImpl::unauthorized);
        var row = sessions.lockOwned(actor.sid(), actor.userId()).orElseThrow(SessionServiceImpl::unauthorized);
        if (!row.getAccessExpiresAt().isAfter(clock.instant()))
            throw unauthorized();
    }

    @Override
    @Transactional
    public RevokedSession revokeCurrent(VerifiedLogoutProof proof) {
        if (proof.userId() <= 0 || proof.sid() <= 0)
            throw unauthorized();
        var found = users.findByIdForUpdate(proof.userId());
        var row = sessions.lockOwned(proof.sid(), proof.userId());
        Instant now = clock.instant();
        if (!now.isBefore(proof.expiresAt()))
            throw unauthorized();
        if (switches.isOn(ConfigSwitchName.MAINTENANCE_MODE)
                && (found.isEmpty() || found.orElseThrow().getRole() != vn.ishare.user.enums.UserRole.ADMIN))
            throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE).with("maintenance", true);
        if (proof instanceof VerifiedLogoutProof.Refresh refresh) {
            if (row.isEmpty() || !row.orElseThrow().getRefreshToken().equals(refresh.hash())
                    || !now.isBefore(row.orElseThrow().getRefreshExpiresAt()))
                throw unauthorized();
        }
        if (row.isPresent()) {
            sessions.deleteOwned(proof.sid(), proof.userId());
            found.ifPresent(user -> user.forgetDeletedLoginSessions(List.of(proof.sid())));
        }
        return new RevokedSession(proof.userId(), proof.sid());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean revokeOwned(long userId, long sid) {
        var user = users.findByIdForUpdate(userId).orElseThrow(SessionServiceImpl::unauthorized);
        var row = sessions.lockOwned(sid, userId);
        if (row.isEmpty())
            return false;
        sessions.delete(row.orElseThrow());
        sessions.flush();
        user.forgetDeletedLoginSessions(List.of(sid));
        return true;
    }

    private AccessView access(User user, Instant now) {
        Long current = policies.findFirstByReleasedAtLessThanEqualOrderByReleasedAtDescIdDesc(now)
                .map(PolicyVersionRepository.PolicyIdentity::getId).orElse(null);
        return decisions.resolve(new AccessInput(user.getRole(), user.getStatus(), user.getVerificationLevel(),
                switches.isOn(ConfigSwitchName.MAINTENANCE_MODE), current,
                current != null && consents.existsByUser_IdAndPolicyVersion_Id(user.getId(), current),
                restrictions.currentBanDeadline(user.getId()).orElse(null), now));
    }

    private AuthView auth(User user, AccessView access, IssuedSession issued) {
        return new AuthView(issued.accessToken().value(), issued.accessToken().expiresAt(), issued.refreshToken(),
                issued.refreshExpiresAt(),
                mapper.map(user, profiles.avatarByUserId(user.getId()).orElse(null)), access);
    }

    private static Instant expiry(Instant now, Duration ttl) {
        return now.truncatedTo(java.time.temporal.ChronoUnit.SECONDS).plus(ttl);
    }

    private static BusinessException unauthorized() {
        return new BusinessException(CommonErrorCode.UNAUTHENTICATED);
    }
}
