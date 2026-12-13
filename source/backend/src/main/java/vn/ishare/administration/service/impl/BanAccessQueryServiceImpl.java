package vn.ishare.administration.service.impl;
import java.time.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import vn.ishare.administration.repository.sanction.BanRepository;
import vn.ishare.administration.enums.*;
import vn.ishare.administration.dto.response.BanAccessView;
import vn.ishare.administration.service.interfaces.BanAccessQueryService;
import vn.ishare.common.security.*;
import vn.ishare.common.exception.*;
/** Owner-only current-ban projection; never accepts a client-selected account or ban id. */
@Service
public class BanAccessQueryServiceImpl implements BanAccessQueryService {
 private final BanRepository bans;private final AccountGate gate;private final Clock clock;
 public BanAccessQueryServiceImpl(BanRepository bans,AccountGate gate,Clock clock){this.bans=bans;this.gate=gate;this.clock=clock;}
 @Override @Transactional(readOnly=true) public BanAccessView currentForSelf(CurrentUser actor){
  var decision=gate.check(actor,RequestOperation.READ_CURRENT_BAN);
  if(!decision.allowed())throw new BusinessException(decision.status()==401?CommonErrorCode.UNAUTHENTICATED:decision.status()==503?CommonErrorCode.SERVICE_UNAVAILABLE:CommonErrorCode.ACCESS_DENIED);
  var found=bans.currentForUser(actor.userId(),PageRequest.of(0,1));
  if(found.isEmpty())throw new BusinessException(CommonErrorCode.CONFLICT);
  var b=found.getFirst();Instant now=clock.instant();
  if(b.getStartedAt().isAfter(now))throw new BusinessException(CommonErrorCode.CONFLICT);
  if(b.getKind()==BanKind.TEMPORARY&&(b.getDuration()==null||(b.getDuration()!=30&&b.getDuration()!=90)))throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE);
  Instant ends=b.getKind()==BanKind.TEMPORARY?b.getStartedAt().plus(Duration.ofDays(b.getDuration())):null;
  if(ends!=null&&!now.isBefore(ends))throw new BusinessException(CommonErrorCode.CONFLICT);
  Instant deadline=ends!=null?ends:b.getStartedAt().plus(Duration.ofDays(90));
  if(b.getAppealId()!=null&&b.getAppealConclusion()==AppealConclusion.ACCEPTED)throw new BusinessException(CommonErrorCode.CONFLICT);
  String status=b.getAppealId()==null?"NONE":b.getAppealStatus()==AppealStatus.PENDING?"PENDING":"REJECTED";
  return new BanAccessView(b.getId(),b.getReason(),b.getKind().name(),b.getStartedAt(),ends,deadline,b.getAppealId()==null&&now.isBefore(deadline),status,b.getAppealReason(),now);
 }
}
