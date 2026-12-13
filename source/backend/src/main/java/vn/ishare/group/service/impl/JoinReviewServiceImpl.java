package vn.ishare.group.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.response.JoinDecisionView;
import vn.ishare.group.dto.response.JoinRequestPage;
import vn.ishare.group.dto.response.JoinRequestView;
import vn.ishare.group.entity.Group;
import vn.ishare.group.entity.GroupJoinRequest;
import vn.ishare.group.entity.GroupMember;
import vn.ishare.group.enums.GroupJoinRequestStatus;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.group.mapper.JoinReviewMapper;
import vn.ishare.group.repository.GroupJoinBlockRepository;
import vn.ishare.group.repository.GroupJoinRequestRepository;
import vn.ishare.group.repository.GroupMemberRepository;
import vn.ishare.group.repository.GroupRepository;
import vn.ishare.group.service.interfaces.JoinReviewService;
import vn.ishare.group.spi.GroupUserPort;
import vn.ishare.group.spi.GroupUserPort.ActorContext;
import vn.ishare.group.spi.GroupUserPort.PresentedUser;
import vn.ishare.user.entity.User;

@Service
public class JoinReviewServiceImpl implements JoinReviewService {

	private static final int PAGE_SIZE = 20;

	private final GroupRepository groupRepo;
	private final GroupMemberRepository memberRepo;
	private final GroupJoinRequestRepository joinRequestRepo;
	private final GroupJoinBlockRepository blockRepo;
	private final GroupUserPort userPort;
	private final GroupFeaturePolicy featurePolicy;
	private final GroupPermissions permissions;
	private final JoinReviewMapper mapper;
	private final Clock clock;

	public JoinReviewServiceImpl(
		GroupRepository groupRepo,
		GroupMemberRepository memberRepo,
		GroupJoinRequestRepository joinRequestRepo,
		GroupJoinBlockRepository blockRepo,
		GroupUserPort userPort,
		GroupFeaturePolicy featurePolicy,
		GroupPermissions permissions,
		JoinReviewMapper mapper,
		Clock clock) {
		this.groupRepo = groupRepo;
		this.memberRepo = memberRepo;
		this.joinRequestRepo = joinRequestRepo;
		this.blockRepo = blockRepo;
		this.userPort = userPort;
		this.featurePolicy = featurePolicy;
		this.permissions = permissions;
		this.mapper = mapper;
		this.clock = clock;
	}

	@Override
	@Transactional(readOnly = true)
	public JoinRequestPage listPending(@Nullable CurrentUser actor, long groupId, @Nullable String cursor) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		Group group = groupRepo.findById(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupRole role = memberRepo.findActiveRole(groupId, ctx.userId()).orElse(null);
		permissions.requireJoinReviewerRead(group, role);

		Long cursorId = parseIdCursor(cursor);
		PageRequest req = PageRequest.of(0, PAGE_SIZE + 1);
		List<GroupJoinRequest> rows = cursorId == null
			? joinRequestRepo.pagePendingFirst(groupId, req)
			: joinRequestRepo.pagePendingAfter(groupId, cursorId, req);

		boolean hasMore = rows.size() > PAGE_SIZE;
		List<GroupJoinRequest> pageRows = hasMore ? rows.subList(0, PAGE_SIZE) : rows;
		Set<Long> userIds = pageRows.stream()
			.map(r -> r.getRequester() != null ? r.getRequester().getId() : null)
			.filter(id -> id != null)
			.collect(Collectors.toSet());
		Map<Long, PresentedUser> presented = userPort.presentUsers(userIds, actor);
		String nextCursor = hasMore ? String.valueOf(pageRows.getLast().getId()) : null;
		return mapper.page(pageRows, presented, nextCursor);
	}

	@Override
	@Transactional(readOnly = true)
	public long requestRequesterId(@Nullable CurrentUser actor, long groupId, long requestId) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);
		GroupJoinRequest req = joinRequestRepo.findById(requestId)
			.filter(r -> r.getGroup() != null && Long.valueOf(groupId).equals(r.getGroup().getId()))
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy yêu cầu tham gia"));
		return req.getRequester() != null && req.getRequester().getId() != null ? req.getRequester().getId() : 0L;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public ApproveTxResult approve(@Nullable CurrentUser actor, long groupId, long requestId, long plannedRequesterId) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		Map<Long, User> locked = userPort.lockUsersAsc(List.of(ctx.userId(), plannedRequesterId)).stream()
			.collect(Collectors.toMap(User::getId, Function.identity()));
		User actorUser = locked.get(ctx.userId());

		Group group = groupRepo.findByIdForUpdate(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupRole role = memberRepo.findActiveRole(groupId, ctx.userId()).orElse(null);
		permissions.requireJoinReviewerWrite(group, role);

		GroupJoinRequest joinReq = joinRequestRepo.findByIdAndGroupForUpdate(requestId, groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy yêu cầu tham gia"));
		if (joinReq.getStatus() != GroupJoinRequestStatus.PENDING) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Yêu cầu tham gia đã được xử lý trước đó");
		}
		long reqUid = joinReq.getRequester() != null && joinReq.getRequester().getId() != null
			? joinReq.getRequester().getId() : 0L;
		if (reqUid != plannedRequesterId) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Dữ liệu yêu cầu đã thay đổi");
		}
		if (blockRepo.existsBlock(groupId, reqUid)) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Người dùng đang bị chặn tham gia nhóm");
		}
		if (memberRepo.findActiveRole(groupId, reqUid).isPresent()) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Người dùng đã là thành viên nhóm");
		}

		User requesterUser = locked.get(reqUid);
		Instant now = clock.instant();
		joinReq.approve();
		GroupMember member = memberRepo.saveAndFlush(
			GroupMember.create(GroupRole.MEMBER, now, null, requesterUser, group));

		return new ApproveTxResult(
			mapper.approved(joinReq, member),
			group,
			actorUser,
			requesterUser);
	}

	@Override
	@Transactional
	public JoinDecisionView reject(@Nullable CurrentUser actor, long groupId, long requestId) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		userPort.lockUser(ctx.userId());
		Group group = groupRepo.findByIdForUpdate(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupRole role = memberRepo.findActiveRole(groupId, ctx.userId()).orElse(null);
		permissions.requireJoinReviewerWrite(group, role);

		GroupJoinRequest joinReq = joinRequestRepo.findByIdAndGroupForUpdate(requestId, groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy yêu cầu tham gia"));
		if (joinReq.getStatus() != GroupJoinRequestStatus.PENDING) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Yêu cầu tham gia đã được xử lý trước đó");
		}

		joinReq.reject();
		joinRequestRepo.flush();
		return mapper.rejected(joinReq);
	}

	private static @Nullable Long parseIdCursor(@Nullable String cursor) {
		if (cursor == null || cursor.isBlank()) {
			return null;
		}
		try {
			return Long.parseLong(cursor);
		} catch (NumberFormatException ex) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Con trỏ phân trang không hợp lệ");
		}
	}
}
