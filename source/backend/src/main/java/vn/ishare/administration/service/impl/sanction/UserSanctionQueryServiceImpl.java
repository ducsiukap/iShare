package vn.ishare.administration.service.impl.sanction;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.ishare.administration.dto.response.PersonRef;
import vn.ishare.administration.dto.response.UserSanctionsView;
import vn.ishare.administration.dto.response.UserSanctionsView.BanItem;
import vn.ishare.administration.dto.response.UserSanctionsView.Standing;
import vn.ishare.administration.dto.response.UserSanctionsView.WarningItem;
import vn.ishare.administration.enums.BanKind;
import vn.ishare.administration.enums.BanStatus;
import vn.ishare.administration.repository.sanction.BanRepository;
import vn.ishare.administration.repository.sanction.WarningRepository;
import vn.ishare.administration.service.interfaces.sanction.UserSanctionQueryService;
import vn.ishare.administration.service.report.CaseAccessPolicy;
import vn.ishare.administration.service.sanction.SanctionPolicy;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.response.UserSummary;
import vn.ishare.user.dto.response.WarningStatusView;
import vn.ishare.user.service.interfaces.UserQueryService;

@Service
public class UserSanctionQueryServiceImpl implements UserSanctionQueryService {

	private final WarningRepository warnings;
	private final BanRepository bans;
	private final UserQueryService users;
	private final CaseAccessPolicy access;
	private final Clock clock;

	public UserSanctionQueryServiceImpl(WarningRepository warnings, BanRepository bans, UserQueryService users,
		CaseAccessPolicy access, Clock clock) {
		this.warnings = warnings;
		this.bans = bans;
		this.users = users;
		this.access = access;
		this.clock = clock;
	}

	@Override
	@Transactional(readOnly = true)
	public UserSanctionsView get(CurrentUser actor, long userId) {
		UserSummary viewer = users.findSummary(actor.userId()).orElseThrow(() -> new BusinessException(CommonErrorCode.ACCESS_DENIED));
		if (viewer.role() != vn.ishare.user.enums.UserRole.MODERATOR && viewer.role() != vn.ishare.user.enums.UserRole.ADMIN) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED);
		}
		UserSummary target = users.findSummary(userId).filter(t -> access.canViewSanctions(viewer, t))
			.orElseThrow(() -> BusinessException.notFound("tài khoản"));
		Instant now = clock.instant();

		WarningStatusView stored = users.getWarningStatus(userId);
		SanctionPolicy.Standing current = SanctionPolicy.decay(stored.warningCount(), stored.probationEndsAt(), now);

		List<WarningRepository.ForUser> warningRows = warnings.findForUser(userId);
		List<BanRepository.ForUser> banRows = bans.findForUser(userId);
		Set<Long> ids = new HashSet<>();
		for (var w : warningRows) if (w.getIssuedById() != null) ids.add(w.getIssuedById());
		for (var b : banRows) if (b.getBannedById() != null) ids.add(b.getBannedById());
		Map<Long, UserSummary> names = users.findSummaries(ids);

		List<WarningItem> warningItems = new ArrayList<>();
		for (var w : warningRows) {
			warningItems.add(new WarningItem(w.getId(), w.getIssuedAt(), w.getReason(), w.getStatus(), w.getLevelAfter(),
				w.getIssuedByAi(), person(names, w.getIssuedById()), w.getCaseId()));
		}
		List<BanItem> banItems = new ArrayList<>();
		BanItem active = null;
		for (var b : banRows) {
			@Nullable Instant ends = b.getKind() == BanKind.TEMPORARY && b.getDuration() != null
				? SanctionPolicy.banEnds(b.getStartedAt(), b.getDuration()) : null;
			BanItem item = new BanItem(b.getId(), b.getKind(), b.getDuration(), b.getStartedAt(), ends, b.getStatus(), b.getReason(),
				person(names, b.getBannedById()), b.getCaseId());
			banItems.add(item);
			if (active == null && b.getStatus() == BanStatus.ACTIVE) active = item;
		}
		return new UserSanctionsView(PersonRef.of(target), new Standing(current.level(), current.count(), current.probationEndsAt()),
			active, warningItems, banItems);
	}

	private static @Nullable PersonRef person(Map<Long, UserSummary> names, @Nullable Long id) {
		if (id == null) return null;
		UserSummary summary = names.get(id);
		return summary == null ? null : PersonRef.of(summary);
	}
}
