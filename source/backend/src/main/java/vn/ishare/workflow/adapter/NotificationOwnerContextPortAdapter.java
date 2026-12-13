package vn.ishare.workflow.adapter;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.entity.Group;
import vn.ishare.group.enums.GroupModState;
import vn.ishare.group.enums.GroupPrivacy;
import vn.ishare.group.repository.GroupMemberRepository;
import vn.ishare.group.repository.GroupRepository;
import vn.ishare.notification.spi.NotificationOwnerContextPort;
import vn.ishare.notification.spi.NotificationPostPort.ResolvedTarget;
import vn.ishare.notification.spi.NotificationPostPort.TargetMode;

@Component
@Primary
public class NotificationOwnerContextPortAdapter implements NotificationOwnerContextPort {

	private final GroupRepository groupRepo;
	private final GroupMemberRepository memberRepo;

	public NotificationOwnerContextPortAdapter(GroupRepository groupRepo, GroupMemberRepository memberRepo) {
		this.groupRepo = groupRepo;
		this.memberRepo = memberRepo;
	}

	@Override
	public Map<ContextRef, NoticeContext> noticeLabelsAndActions(long viewerId, Set<ContextRef> refs) {
		List<Long> groupIds = refs.stream()
			.filter(ref -> ref.kind() == ContextKind.GROUP)
			.map(ContextRef::id)
			.distinct()
			.toList();
		if (groupIds.isEmpty()) {
			return Map.of();
		}
		Map<ContextRef, NoticeContext> result = new HashMap<>();
		for (Group group : groupRepo.findAllById(groupIds)) {
			if (group.getId() != null && !group.isDeleted() && group.getModState() != GroupModState.HIDDEN) {
				result.put(
					new ContextRef(ContextKind.GROUP, group.getId()),
					new NoticeContext(group.getName(), false, "GROUP"));
			}
		}
		return Map.copyOf(result);
	}

	@Override
	public Optional<ResolvedTarget> resolveNonPostTarget(@Nullable CurrentUser actor, ContextRef ref) {
		if (ref.kind() != ContextKind.GROUP) {
			return Optional.empty();
		}
		Group group = groupRepo.findById(ref.id()).orElse(null);
		if (group == null || group.isDeleted() || group.getModState() == GroupModState.HIDDEN) {
			return Optional.empty();
		}
		if (group.getPrivacy() == GroupPrivacy.PRIVATE) {
			if (actor == null || memberRepo.findActiveRole(ref.id(), actor.userId()).isEmpty()) {
				return Optional.empty();
			}
		}
		return Optional.of(new ResolvedTarget(TargetMode.NORMAL, "/g/" + ref.id()));
	}
}
