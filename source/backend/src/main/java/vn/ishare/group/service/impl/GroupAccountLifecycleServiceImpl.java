package vn.ishare.group.service.impl;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.group.dto.internal.SuccessionOutcome;
import vn.ishare.group.dto.internal.SuccessionOutcome.GroupTransfer;
import vn.ishare.group.dto.internal.SuccessionOutcome.Kind;
import vn.ishare.group.dto.internal.SuccessionPlan;
import vn.ishare.group.service.interfaces.GroupAccountLifecycleService;
import vn.ishare.group.service.interfaces.OwnerSuccessionService;

@Service
public class GroupAccountLifecycleServiceImpl implements GroupAccountLifecycleService {

	private final OwnerSuccessionService successionService;

	public GroupAccountLifecycleServiceImpl(OwnerSuccessionService successionService) {
		this.successionService = successionService;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public SuccessionPlan onDeactivated(long userId, Instant now) {
		SuccessionOutcome outcome = successionService.applyOwnerUnavailable(userId, now);
		List<SuccessionPlan.Transfer> transfers = new ArrayList<>();
		for (GroupTransfer t : outcome.transfers()) {
			if (t.kind() == Kind.REQUIRES_DECISION) {
				throw new BusinessException(CommonErrorCode.CONFLICT, "Không thể xác định người kế nhiệm nhóm duy nhất");
			}
			if (t.kind() == Kind.TRANSFERRED && t.newOwner() != null && t.group() != null) {
				transfers.add(new SuccessionPlan.Transfer(t.newOwner(), t.group()));
			}
		}
		return new SuccessionPlan(transfers);
	}
}
