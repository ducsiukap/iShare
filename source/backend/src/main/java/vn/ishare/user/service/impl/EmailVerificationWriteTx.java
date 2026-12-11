package vn.ishare.user.service.impl;
import java.time.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.*;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.internal.VerificationMail;
import vn.ishare.user.dto.response.AuthView;
import vn.ishare.user.dto.response.VerificationView;
import vn.ishare.user.entity.*;
import vn.ishare.user.enums.*;
import vn.ishare.user.repository.*;
import vn.ishare.user.security.TokenHasher;
import vn.ishare.user.service.interfaces.SessionService;
@Service
public class EmailVerificationWriteTx {
    private final UserRepository users; private final MagicLinkRepository links; private final SessionService sessions;
    private final TokenHasher hasher; private final Clock clock;
    public EmailVerificationWriteTx(UserRepository users,MagicLinkRepository links,SessionService sessions,TokenHasher hasher,Clock clock) {
        this.users=users;this.links=links;this.sessions=sessions;this.hasher=hasher;this.clock=clock;
    }
    private void admit(User user) {
        var access=sessions.accessForLockedUser(user);
        if(access.destination()==Destination.BANNED) throw new BusinessException(CommonErrorCode.ACCESS_DENIED).with("access",access);
    }
    @Transactional(readOnly=true) public VerificationView status(CurrentUser actor) {
        var snapshot=sessions.snapshot(actor);
        if(snapshot.access().destination()!=Destination.VERIFY_EMAIL) throw new BusinessException(CommonErrorCode.CONFLICT);
        var user=users.findById(actor.userId()).orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
        var latest=links.findFirstByUser_IdAndPurposeOrderBySentAtDescIdDesc(actor.userId(),MagicLinkPurpose.EMAIL_VERIFICATION)
            .orElseThrow(() -> new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE));
        return new VerificationView(user.getEmail(),latest.getSentAt(),latest.getSentAt().plusSeconds(60),"UNCONFIRMED");
    }
    @Transactional public VerificationMail resend(CurrentUser actor) {
        var user=users.findByIdForUpdate(actor.userId()).orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
        sessions.requireUsable(actor,clock.instant()); admit(user); Instant now=clock.instant();
        if(user.getVerificationLevel()!=VerificationLevel.NONE) throw new BusinessException(CommonErrorCode.CONFLICT);
        var last=links.findFirstByUser_IdAndPurposeOrderBySentAtDescIdDesc(actor.userId(),MagicLinkPurpose.EMAIL_VERIFICATION);
        if(last.isPresent() && now.isBefore(last.get().getSentAt().plusSeconds(60))) {
            long nanos=Duration.between(now,last.get().getSentAt().plusSeconds(60)).toNanos();
            throw new BusinessException(CommonErrorCode.RATE_LIMITED).with("retryAfterSeconds",(nanos+999999999L)/1000000000L);
        }
        String raw=hasher.newOpaqueToken();
        Instant sentAt=now.truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        links.saveAndFlush(new MagicLink(MagicLinkPurpose.EMAIL_VERIFICATION,hasher.hash(raw),sentAt,false,user));
        return new VerificationMail(user.getEmail(),raw,sentAt,null);
    }
    @Transactional public AuthView verify(String raw,String device) {
        if(raw==null || !raw.matches("[A-Za-z0-9_-]{43}")) throw new BusinessException(CommonErrorCode.BAD_REQUEST);
        var locator=links.locate(hasher.hash(raw),MagicLinkPurpose.EMAIL_VERIFICATION).orElseThrow(() -> new BusinessException(CommonErrorCode.BAD_REQUEST));
        var user=users.findByIdForUpdate(locator.getUserId()).orElseThrow(() -> new BusinessException(CommonErrorCode.BAD_REQUEST));
        var link=links.findByIdAndUser_Id(locator.getId(),locator.getUserId()).orElseThrow(() -> new BusinessException(CommonErrorCode.BAD_REQUEST));
        Instant now=clock.instant();
        var latest=links.findFirstByUser_IdAndPurposeOrderBySentAtDescIdDesc(user.getId(),MagicLinkPurpose.EMAIL_VERIFICATION).orElseThrow();
        if(link.isUsed() || !latest.getId().equals(link.getId())) throw new BusinessException(CommonErrorCode.CONFLICT);
        if(!now.isBefore(link.getSentAt().plusSeconds(3600))) throw new BusinessException(CommonErrorCode.GONE,"Liên kết xác minh đã hết hạn");
        admit(user);
        link.markUsed(); user.verifyEmail();
        return sessions.issueAndMap(user,device,now);
    }
}
