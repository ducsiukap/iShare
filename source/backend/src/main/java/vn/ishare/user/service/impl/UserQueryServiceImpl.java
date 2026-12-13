package vn.ishare.user.service.impl;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.user.dto.response.UserSummary;
import vn.ishare.user.dto.response.WarningStatusView;
import vn.ishare.user.repository.UserRepository;
import vn.ishare.user.repository.UserWarningStatusRepository;
import vn.ishare.user.service.interfaces.UserQueryService;

@Service
@Transactional(readOnly = true)
public class UserQueryServiceImpl implements UserQueryService {
	private final UserRepository users;
	private final UserWarningStatusRepository warnings;

	public UserQueryServiceImpl(UserRepository users, UserWarningStatusRepository warnings) {
		this.users = users;
		this.warnings = warnings;
	}

	@Override
	public Optional<UserSummary> findSummary(long userId) {
		return users.summariesByIds(java.util.List.of(userId)).stream().findFirst();
	}

	@Override
	public Map<Long, UserSummary> findSummaries(Collection<Long> userIds) {
		if (userIds.isEmpty()) return Map.of();
		Map<Long, UserSummary> out = new HashMap<>();
		for (UserSummary row : users.summariesByIds(userIds)) out.put(row.userId(), row);
		return out;
	}

	@Override
	public WarningStatusView getWarningStatus(long userId) {
		return warnings.findByUser_Id(userId)
			.map(w -> new WarningStatusView(w.getWarningCount(), w.getProbationEndsAt(), w.getBanEndsAt()))
			.orElse(WarningStatusView.CLEAN);
	}
}
