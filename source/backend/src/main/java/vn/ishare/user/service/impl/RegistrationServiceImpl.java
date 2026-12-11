package vn.ishare.user.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.dao.DataIntegrityViolationException;
import vn.ishare.common.exception.*;
import vn.ishare.user.dto.request.RegisterRequest;
import vn.ishare.user.dto.response.RegistrationView;
import vn.ishare.user.service.interfaces.*;
import vn.ishare.user.validation.PasswordRules;

@Service
public class RegistrationServiceImpl implements RegistrationService {
    private final RegistrationWriteTx writes;
    private final PasswordEncoder encoder;
    private final AuthMailService mail;

    public RegistrationServiceImpl(RegistrationWriteTx writes, PasswordEncoder encoder, AuthMailService mail) {
        this.writes = writes;
        this.encoder = encoder;
        this.mail = mail;
    }

    @Override
    @Transactional(propagation = Propagation.NEVER)
    public RegistrationView register(RegisterRequest request) {
        if (!request.policyAccepted())
            throw new BusinessException(CommonErrorCode.BAD_REQUEST);
        PasswordRules.requireNewPassword(request.password(), request.repeatPassword());
        String encoded = encoder.encode(request.password());
        vn.ishare.user.dto.internal.VerificationMail committed;
        try {
            committed = writes.register(request, encoded);
        } catch (DataIntegrityViolationException conflict) {
            throw new BusinessException(CommonErrorCode.CONFLICT);
        }
        String delivery = "SENT";
        try {
            mail.sendVerification(committed.email(), committed.rawToken());
        } catch (RuntimeException unconfirmed) {
            delivery = "UNCONFIRMED";
        }
        return new RegistrationView(committed.email(), committed.sentAt(), committed.sentAt().plusSeconds(60), delivery,
                committed.auth());
    }
}
