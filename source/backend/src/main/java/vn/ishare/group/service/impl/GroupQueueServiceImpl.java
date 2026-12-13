package vn.ishare.group.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.response.GroupQueuePageView;
import vn.ishare.group.dto.response.QueueCommandView;
import vn.ishare.group.dto.response.QueuePostView;
import vn.ishare.group.entity.Group;
import vn.ishare.group.entity.GroupMember;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.group.mapper.QueueMapper;
import vn.ishare.group.repository.GroupMemberRepository;
import vn.ishare.group.repository.GroupRepository;
import vn.ishare.group.service.interfaces.GroupQueueService;
import vn.ishare.group.spi.GroupUserPort;
import vn.ishare.group.spi.GroupUserPort.ActorContext;
import vn.ishare.group.spi.GroupUserPort.PresentedUser;
import vn.ishare.post.entity.Post;
import vn.ishare.post.service.interfaces.PostModerationService;
import vn.ishare.post.service.interfaces.PostQueryService;
import vn.ishare.post.service.interfaces.PostQueryService.GroupQueueQueryPage;

@Service
public class GroupQueueServiceImpl implements GroupQueueService {

	private static final int PAGE_SIZE = 20;

	private final GroupRepository groupRepo;
	private final GroupMemberRepository memberRepo;
	private final GroupUserPort userPort;
	private final GroupFeaturePolicy featurePolicy;
	private final GroupPermissions permissions;
	private final PostQueryService postQueryService;
	private final PostModerationService postModerationService;
	private final QueueMapper mapper;
	private final Clock clock;

	public GroupQueueServiceImpl(
		GroupRepository groupRepo,
		GroupMemberRepository memberRepo,
		GroupUserPort userPort,
		GroupFeaturePolicy featurePolicy,
		GroupPermissions permissions,
		PostQueryService postQueryService,
		PostModerationService postModerationService,
		QueueMapper mapper,
		Clock clock) {
		this.groupRepo = groupRepo;
		this.memberRepo = memberRepo;
		this.userPort = userPort;
		this.featurePolicy = featurePolicy;
		this.permissions = permissions;
		this.postQueryService = postQueryService;
		this.postModerationService = postModerationService;
		this.mapper = mapper;
		this.clock = clock;
	}

	@Override
	@Transactional(readOnly = true)
	public GroupQueuePageView list(@Nullable CurrentUser actor, long groupId, @Nullable String cursor) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		Group group = groupRepo.findById(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupMember viewerMember = memberRepo.findActiveMember(groupId, ctx.userId()).orElse(null);
		permissions.requireQueueRead(group, viewerMember != null ? viewerMember.getRole() : null);

		GroupQueueQueryPage page = postQueryService.groupQueuePage(groupId, cursor, PAGE_SIZE);
		Map<Long, PresentedUser> holders = presentHolders(page.items(), actor);
		return mapper.page(
			page.items(),
			holders,
			viewerMember.getId() != null ? viewerMember.getId() : 0L,
			viewerMember.getRole(),
			ctx.userId(),
			clock.instant(),
			page.nextCursor());
	}

	@Override
	@Transactional
	public QueuePostView open(@Nullable CurrentUser actor, long groupId, long postId, long reviewVersion) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		Group group = groupRepo.findById(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupMember viewerMember = memberRepo.findActiveMember(groupId, ctx.userId()).orElse(null);
		permissions.requireQueueRead(group, viewerMember != null ? viewerMember.getRole() : null);

		long memberId = viewerMember.getId() != null ? viewerMember.getId() : 0L;
		Instant now = clock.instant();
		Post post = postModerationService.openGroupQueuePost(groupId, postId, memberId, reviewVersion, now);
		Map<Long, PresentedUser> holders = presentHolders(List.of(post), actor);
		return mapper.postView(post, holders, memberId, viewerMember.getRole(), ctx.userId(), now);
	}

	@Override
	@Transactional
	public QueueCommandView claim(@Nullable CurrentUser actor, long groupId, long postId, long reviewVersion) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		userPort.lockUser(ctx.userId());
		Group group = groupRepo.findByIdForUpdate(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupMember claimerMember = memberRepo.findActiveMemberForUpdate(groupId, ctx.userId()).orElse(null);
		permissions.requireQueueWrite(group, claimerMember != null ? claimerMember.getRole() : null);

		Instant now = clock.instant();
		Post post = postModerationService.claimGroupPost(
			groupId,
			postId,
			claimerMember,
			claimerMember.getRole() == GroupRole.GROUP_MOD,
			reviewVersion,
			now);
		Map<Long, PresentedUser> holders = presentHolders(List.of(post), actor);
		return mapper.command(post, holders, now);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public QueueDecisionResult approve(
		@Nullable CurrentUser actor,
		long groupId,
		long postId,
		long reviewVersion,
		long holdVersion) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		userPort.lockUser(ctx.userId());
		Group group = groupRepo.findByIdForUpdate(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupMember holderMember = memberRepo.findActiveMemberForUpdate(groupId, ctx.userId()).orElse(null);
		permissions.requireQueueWrite(group, holderMember != null ? holderMember.getRole() : null);

		Instant now = clock.instant();
		long holderId = holderMember.getId() != null ? holderMember.getId() : 0L;
		Post post = postModerationService.approveGroupPost(groupId, postId, holderId, reviewVersion, holdVersion, now);
		return new QueueDecisionResult(mapper.command(post, Map.of(), now), group, post);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public QueueDecisionResult reject(
		@Nullable CurrentUser actor,
		long groupId,
		long postId,
		long reviewVersion,
		long holdVersion,
		String reason) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		userPort.lockUser(ctx.userId());
		Group group = groupRepo.findByIdForUpdate(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupMember holderMember = memberRepo.findActiveMemberForUpdate(groupId, ctx.userId()).orElse(null);
		permissions.requireQueueWrite(group, holderMember != null ? holderMember.getRole() : null);

		Instant now = clock.instant();
		long holderId = holderMember.getId() != null ? holderMember.getId() : 0L;
		Post post = postModerationService.rejectGroupPost(groupId, postId, holderId, reviewVersion, holdVersion, reason, now);
		return new QueueDecisionResult(mapper.command(post, Map.of(), now), group, post);
	}

	private Map<Long, PresentedUser> presentHolders(List<Post> posts, @Nullable CurrentUser viewer) {
		Set<Long> holderUserIds = posts.stream()
			.map(Post::getGroupHolder)
			.filter(h -> h != null && h.getUser() != null && h.getUser().getId() != null)
			.map(h -> h.getUser().getId())
			.collect(Collectors.toSet());
		return holderUserIds.isEmpty() ? Map.of() : userPort.presentUsers(holderUserIds, viewer);
	}
}
