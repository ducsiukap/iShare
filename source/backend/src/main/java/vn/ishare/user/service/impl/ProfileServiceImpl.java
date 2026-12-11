package vn.ishare.user.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.dao.DataIntegrityViolationException;
import vn.ishare.common.exception.*;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.request.SetupRequest;
import vn.ishare.user.dto.response.SessionSnapshot;
import vn.ishare.user.service.interfaces.ProfileService;
import vn.ishare.user.validation.*;

@Service
public class ProfileServiceImpl implements ProfileService {
    private final SetupWriteTx writes;
    private final ProfileEditWriteTx edits;
    private final vn.ishare.user.repository.UserRepository users;

    public ProfileServiceImpl(SetupWriteTx writes, ProfileEditWriteTx edits,
            vn.ishare.user.repository.UserRepository users) {
        this.writes = writes;
        this.edits = edits;
        this.users = users;
    }

    @Override
    public SessionSnapshot completeSetup(CurrentUser actor, SetupRequest request) {
        String username = ProfileTextRules.username(request.username()),
                displayName = ProfileTextRules.displayName(request.displayName());
        String bio = BioText.normalizeAndCount(request.bio() == null ? "" : request.bio()).value();
        try {
            return writes.complete(actor, request, username, displayName, bio);
        } catch (DataIntegrityViolationException conflict) {
            throw new BusinessException(CommonErrorCode.CONFLICT);
        }
    }

    @Override
    public vn.ishare.user.dto.response.EditProfileView editForm(CurrentUser actor) {
        return edits.editForm(actor);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.NEVER)
    public vn.ishare.user.dto.response.ProfileEditResult update(CurrentUser actor,
            vn.ishare.user.dto.request.ProfilePatch patch) {
        try {
            return edits.update(actor, patch);
        } catch (DataIntegrityViolationException failure) {
            for (Throwable cause = failure; cause != null; cause = cause.getCause())
                if (cause instanceof org.hibernate.exception.ConstraintViolationException constraint
                        && "uq_users_username_lower".equals(constraint.getConstraintName()))
                    throw ProfileEditWriteTx.usernameConflict();
            boolean unique = false;
            for (Throwable cause = failure; cause != null; cause = cause.getCause())
                if (cause instanceof java.sql.SQLException sql && "23505".equals(sql.getSQLState()))
                    unique = true;
            if (unique && patch.has("username")
                    && users.existsByUsernameIgnoreCaseAndIdNot(patch.text("username"), actor.userId()))
                throw ProfileEditWriteTx.usernameConflict();
            throw failure;
        }
    }

}
