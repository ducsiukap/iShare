package vn.ishare.user.service.impl;

import java.time.Instant;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.common.exception.*;
import vn.ishare.user.entity.UserWarningStatus;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.repository.*;
import vn.ishare.user.service.interfaces.UserRestrictionService;

@Service
public class UserRestrictionServiceImpl implements UserRestrictionService {
    private final UserRepository users;
    private final UserWarningStatusRepository warnings;

    public UserRestrictionServiceImpl(UserRepository users, UserWarningStatusRepository warnings) {
        this.users = users;
        this.warnings = warnings;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Instant> currentBanDeadline(long userId) {
        return warnings.banDeadline(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isOnProbation(long userId, Instant now) {
        return warnings.findByUser_Id(userId)
            .map(w -> w.getProbationEndsAt() != null && now.isBefore(w.getProbationEndsAt()))
            .orElse(false);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void setBanDeadline(long userId, @Nullable Instant endsAt) {
        var user = users.findByIdForUpdate(userId).orElseThrow(() -> BusinessException.notFound("Tài khoản"));
        if (user.getStatus() != AccountStatus.BANNED)
            throw new BusinessException(CommonErrorCode.CONFLICT);
        var restriction = warnings.findByUser_Id(userId).orElseGet(() -> new UserWarningStatus(0, null, user));
        restriction.changeBanDeadline(endsAt);
        warnings.save(restriction);
    }
}
