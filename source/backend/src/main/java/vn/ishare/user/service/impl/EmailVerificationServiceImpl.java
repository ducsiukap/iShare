package vn.ishare.user.service.impl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.response.*;
import vn.ishare.user.service.interfaces.*;
@Service
public class EmailVerificationServiceImpl implements EmailVerificationService {
    private final EmailVerificationWriteTx writes; private final AuthMailService mail;
    public EmailVerificationServiceImpl(EmailVerificationWriteTx writes,AuthMailService mail) { this.writes=writes;this.mail=mail; }
    @Override @Transactional(propagation=Propagation.NEVER)
    public VerificationView resend(CurrentUser actor) {
        var committed=writes.resend(actor); String delivery="SENT";
        try { mail.sendVerification(committed.email(),committed.rawToken()); } catch(RuntimeException unknown) { delivery="UNCONFIRMED"; }
        return new VerificationView(committed.email(),committed.sentAt(),committed.sentAt().plusSeconds(60),delivery);
    }
    @Override @Transactional(propagation=Propagation.NEVER)
    public AuthView verify(String raw,String device) { return writes.verify(raw,device); }
    @Override public VerificationView status(CurrentUser actor) { return writes.status(actor); }
}
