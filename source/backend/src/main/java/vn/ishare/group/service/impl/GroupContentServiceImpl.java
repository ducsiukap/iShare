package vn.ishare.group.service.impl;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.entity.Group;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.group.mapper.GroupContentMapper;
import vn.ishare.group.repository.GroupMemberRepository;
import vn.ishare.group.repository.GroupRepository;
import vn.ishare.group.service.interfaces.GroupContentService;
import vn.ishare.group.spi.GroupUserPort;
import vn.ishare.group.spi.GroupUserPort.ActorContext;
import vn.ishare.post.service.interfaces.PostModerationService;
import vn.ishare.post.service.interfaces.PostModerationService.RemovalOutcome;
import vn.ishare.post.service.interfaces.PostQueryService;
import vn.ishare.post.service.interfaces.PostQueryService.ContentRemovalHeader;
import vn.ishare.user.entity.User;

@Service
public class GroupContentServiceImpl implements GroupContentService {

	private final GroupRepository groupRepo;
	private final GroupMemberRepository memberRepo;
	private final GroupUserPort userPort;
	private final GroupFeaturePolicy featurePolicy;
	private final GroupPermissions permissions;
	private final PostQueryService postQueryService;
	private final PostModerationService postModerationService;
	private final GroupContentMapper mapper;

	public GroupContentServiceImpl(
		GroupRepository groupRepo,
		GroupMemberRepository memberRepo,
		GroupUserPort userPort,
		GroupFeaturePolicy featurePolicy,
		GroupPermissions permissions,
		PostQueryService postQueryService,
		PostModerationService postModerationService,
		GroupContentMapper mapper) {
		this.groupRepo = groupRepo;
		this.memberRepo = memberRepo;
		this.userPort = userPort;
		this.featurePolicy = featurePolicy;
		this.permissions = permissions;
		this.postQueryService = postQueryService;
		this.postModerationService = postModerationService;
		this.mapper = mapper;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public RemovalTxResult removeContent(
		@Nullable CurrentUser actor,
		long groupId,
		String targetType,
		long targetId) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		ContentRemovalHeader header = postQueryService.contentRemovalHeader(groupId, targetType, targetId);
		Map<Long, User> locked = userPort.lockUsersAsc(List.of(ctx.userId(), header.authorUserId())).stream()
			.collect(Collectors.toMap(User::getId, Function.identity()));
		User actorUser = locked.get(ctx.userId());
		User authorUser = locked.get(header.authorUserId());

		Group group = groupRepo.findByIdForUpdate(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupRole actorRole = memberRepo.findActiveRole(groupId, ctx.userId()).orElse(null);
		GroupRole authorRole = memberRepo.findActiveRole(groupId, header.authorUserId()).orElse(null);
		permissions.requireRemoval(group, actorRole, authorRole, ctx.userId(), header.authorUserId());

		RemovalOutcome outcome = postModerationService.removeFromGroup(
			groupId, header.targetType(), header.targetId(), header.parentPostId());

		return new RemovalTxResult(
			mapper.removed(groupId, header.targetType(), header.targetId(), outcome.changed()),
			outcome.changed(),
			group,
			outcome.post(),
			actorUser,
			authorUser);
	}
}
