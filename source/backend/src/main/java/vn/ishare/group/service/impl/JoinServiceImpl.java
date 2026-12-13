package vn.ishare.group.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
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
import vn.ishare.group.dto.request.JoinRequest;
import vn.ishare.group.dto.response.JoinOptions;
import vn.ishare.group.dto.response.JoinOutcome;
import vn.ishare.group.entity.Group;
import vn.ishare.group.entity.GroupJoinRequest;
import vn.ishare.group.entity.GroupMember;
import vn.ishare.group.enums.GroupJoinRequestStatus;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.group.mapper.JoinMapper;
import vn.ishare.group.repository.GroupJoinBlockRepository;
import vn.ishare.group.repository.GroupJoinRequestRepository;
import vn.ishare.group.repository.GroupMemberRepository;
import vn.ishare.group.repository.GroupRepository;
import vn.ishare.group.service.interfaces.JoinService;
import vn.ishare.group.spi.GroupUserPort;
import vn.ishare.group.spi.GroupUserPort.ActorContext;
import vn.ishare.user.entity.User;

@Service
public class JoinServiceImpl implements JoinService {

	private final GroupRepository groupRepo;
	private final GroupMemberRepository memberRepo;
	private final GroupJoinRequestRepository joinRequestRepo;
	private final GroupJoinBlockRepository blockRepo;
	private final GroupUserPort userPort;
	private final GroupFeaturePolicy featurePolicy;
	private final GroupPermissions permissions;
	private final JoinMapper mapper;
	private final Clock clock;

	public JoinServiceImpl(
		GroupRepository groupRepo,
		GroupMemberRepository memberRepo,
		GroupJoinRequestRepository joinRequestRepo,
		GroupJoinBlockRepository blockRepo,
		GroupUserPort userPort,
		GroupFeaturePolicy featurePolicy,
		GroupPermissions permissions,
		JoinMapper mapper,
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
	public JoinOptions options(@Nullable CurrentUser actor, long groupId) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		Group group = groupRepo.findById(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		permissions.requireVisibleGroup(group);

		GroupRole role = memberRepo.findActiveRole(groupId, ctx.userId()).orElse(null);
		Long pendingId = role == null ? joinRequestRepo.findPendingIdForUser(groupId, ctx.userId()).orElse(null) : null;
		return mapper.options(group, role, pendingId);
	}

	@Override
	@Transactional(readOnly = true)
	public List<Long> planJoinModerators(@Nullable CurrentUser actor, long groupId) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);
		return memberRepo.findActiveModeratorUserIds(groupId);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public JoinTxResult join(
		@Nullable CurrentUser actor,
		long groupId,
		JoinRequest request,
		List<Long> plannedModIds) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		List<Long> userIdsToLock = new ArrayList<>(plannedModIds.size() + 1);
		userIdsToLock.add(ctx.userId());
		userIdsToLock.addAll(plannedModIds);
		Map<Long, User> lockedUsers = userPort.lockUsersAsc(userIdsToLock).stream()
			.collect(Collectors.toMap(User::getId, Function.identity()));
		User actorUser = lockedUsers.get(ctx.userId());

		Group group = groupRepo.findByIdForUpdate(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupRole currentRole = memberRepo.findActiveRole(groupId, ctx.userId()).orElse(null);
		boolean blocked = blockRepo.existsBlock(groupId, ctx.userId());
		permissions.requireJoin(group, currentRole, blocked);

		Instant now = clock.instant();
		if (group.isInstantJoin()) {
			GroupMember member = memberRepo.saveAndFlush(
				GroupMember.create(GroupRole.MEMBER, now, null, actorUser, group));
			return new JoinTxResult(
				mapper.joined(member),
				group,
				actorUser,
				List.of());
		}

		boolean hasQuestion = group.getJoinQuestion() != null && !group.getJoinQuestion().isBlank();
		String answer = request != null ? request.answer() : null;
		if (hasQuestion && (answer == null || answer.isBlank())) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Vui lòng trả lời câu hỏi tham gia")
				.with("errors", List.of(Map.of("field", "answer", "message", "Câu trả lời không được trống")));
		}
		if (joinRequestRepo.findPendingForUserForUpdate(groupId, ctx.userId()).isPresent()) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Bạn đã có yêu cầu tham gia đang chờ duyệt");
		}

		List<GroupMember> activeMods = memberRepo.findActiveModerators(groupId);
		List<User> modRecipients = new ArrayList<>(activeMods.size());
		for (GroupMember mod : activeMods) {
			long modUid = mod.getUser() != null && mod.getUser().getId() != null ? mod.getUser().getId() : 0L;
			User lockedMod = lockedUsers.get(modUid);
			if (lockedMod == null) {
				throw new BusinessException(CommonErrorCode.CONFLICT, "Danh sách quản trị viên nhóm đã thay đổi, vui lòng thử lại");
			}
			modRecipients.add(lockedMod);
		}

		GroupJoinRequest savedReq = joinRequestRepo.saveAndFlush(
			GroupJoinRequest.create(answer, GroupJoinRequestStatus.PENDING, actorUser, group));

		return new JoinTxResult(
			mapper.pending(savedReq),
			group,
			actorUser,
			List.copyOf(modRecipients));
	}

	@Override
	@Transactional
	public JoinOutcome withdraw(@Nullable CurrentUser actor, long groupId, long requestId) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		userPort.lockUser(ctx.userId());
		Group group = groupRepo.findByIdForUpdate(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupJoinRequest joinReq = joinRequestRepo.findByIdAndGroupForUpdate(requestId, groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy yêu cầu tham gia"));
		permissions.requireOwnWithdraw(group, joinReq, ctx.userId());

		if (joinReq.getStatus() != GroupJoinRequestStatus.PENDING) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Yêu cầu tham gia không còn ở trạng thái chờ duyệt");
		}
		joinReq.withdraw();
		joinRequestRepo.flush();
		return mapper.withdrawn(joinReq);
	}
}
