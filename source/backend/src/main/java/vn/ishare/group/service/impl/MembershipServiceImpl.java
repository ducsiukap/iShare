package vn.ishare.group.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.request.LeaveRequest;
import vn.ishare.group.dto.response.GroupKickView;
import vn.ishare.group.dto.response.GroupLeaveView;
import vn.ishare.group.dto.response.GroupMemberView;
import vn.ishare.group.dto.response.GroupRoleView;
import vn.ishare.group.dto.response.LeavePreview;
import vn.ishare.group.entity.Group;
import vn.ishare.group.entity.GroupMember;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.group.mapper.MembershipMapper;
import vn.ishare.group.repository.GroupMemberRepository;
import vn.ishare.group.repository.GroupRepository;
import vn.ishare.group.service.interfaces.MembershipService;
import vn.ishare.group.spi.GroupUserPort;
import vn.ishare.group.spi.GroupUserPort.ActorContext;
import vn.ishare.group.spi.GroupUserPort.PresentedUser;
import vn.ishare.user.entity.User;

@Service
public class MembershipServiceImpl implements MembershipService {

	private final GroupRepository groupRepo;
	private final GroupMemberRepository memberRepo;
	private final GroupUserPort userPort;
	private final GroupFeaturePolicy featurePolicy;
	private final GroupPermissions permissions;
	private final MembershipMapper mapper;
	private final Clock clock;

	public MembershipServiceImpl(
		GroupRepository groupRepo,
		GroupMemberRepository memberRepo,
		GroupUserPort userPort,
		GroupFeaturePolicy featurePolicy,
		GroupPermissions permissions,
		MembershipMapper mapper,
		Clock clock) {
		this.groupRepo = groupRepo;
		this.memberRepo = memberRepo;
		this.userPort = userPort;
		this.featurePolicy = featurePolicy;
		this.permissions = permissions;
		this.mapper = mapper;
		this.clock = clock;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public RoleTxResult setGroupModerator(
		@Nullable CurrentUser actor,
		long groupId,
		long targetUserId,
		GroupRole desiredRole) {
		if (desiredRole != GroupRole.GROUP_MOD && desiredRole != GroupRole.MEMBER) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Vai trò chỉ định không hợp lệ");
		}
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		Map<Long, User> locked = userPort.lockUsersAsc(List.of(ctx.userId(), targetUserId)).stream()
			.collect(Collectors.toMap(User::getId, Function.identity()));
		User actorUser = locked.get(ctx.userId());
		User targetUser = locked.get(targetUserId);

		Group group = groupRepo.findByIdForUpdate(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupRole actorRole = memberRepo.findActiveRole(groupId, ctx.userId()).orElse(null);
		permissions.requireOwnerRoleChange(group, actorRole, ctx.userId(), targetUserId);

		GroupMember target = memberRepo.findActiveMemberForUpdate(groupId, targetUserId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Thành viên không tồn tại trong nhóm"));

		boolean appointed = false;
		if (desiredRole == GroupRole.GROUP_MOD) {
			if (target.getRole() != GroupRole.MEMBER) {
				throw new BusinessException(CommonErrorCode.CONFLICT, "Chỉ có thể bổ nhiệm thành viên thường làm quản trị viên nhóm");
			}
			target.appointModerator(clock.instant());
			appointed = true;
		} else {
			if (target.getRole() != GroupRole.GROUP_MOD) {
				throw new BusinessException(CommonErrorCode.CONFLICT, "Chỉ có thể giáng cấp quản trị viên nhóm hiện tại");
			}
			target.demoteModerator();
		}
		memberRepo.flush();
		return new RoleTxResult(mapper.role(target, targetUserId), appointed, group, actorUser, targetUser);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public KickTxResult kick(@Nullable CurrentUser actor, long groupId, long targetUserId) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		Map<Long, User> locked = userPort.lockUsersAsc(List.of(ctx.userId(), targetUserId)).stream()
			.collect(Collectors.toMap(User::getId, Function.identity()));
		User actorUser = locked.get(ctx.userId());
		User targetUser = locked.get(targetUserId);

		Group group = groupRepo.findByIdForUpdate(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupRole actorRole = memberRepo.findActiveRole(groupId, ctx.userId()).orElse(null);
		GroupMember target = memberRepo.findActiveMemberForUpdate(groupId, targetUserId).orElse(null);
		GroupRole targetRole = target != null ? target.getRole() : null;
		permissions.requireKick(group, actorRole, targetRole, ctx.userId(), targetUserId);

		target.depart(clock.instant());
		memberRepo.flush();

		return new KickTxResult(mapper.kicked(groupId, targetUserId), group, actorUser, targetUser);
	}

	@Override
	@Transactional(readOnly = true)
	public LeavePreview leavePreview(@Nullable CurrentUser actor, long groupId) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		Group group = groupRepo.findById(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		permissions.requireVisibleGroup(group);

		List<GroupMember> active = memberRepo.findActiveMembers(groupId);
		GroupMember self = active.stream()
			.filter(m -> m.getUser() != null && Long.valueOf(ctx.userId()).equals(m.getUser().getId()))
			.findFirst()
			.orElseThrow(() -> new BusinessException(CommonErrorCode.ACCESS_DENIED, "Bạn không phải thành viên nhóm này"));

		if (self.getRole() != GroupRole.OWNER) {
			return new LeavePreview(groupId, self.getRole(), false, false, List.of());
		}

		List<GroupMember> others = active.stream()
			.filter(m -> !m.getId().equals(self.getId()))
			.toList();
		if (others.isEmpty()) {
			return new LeavePreview(groupId, GroupRole.OWNER, false, true, List.of());
		}

		Set<Long> candIds = others.stream()
			.map(m -> m.getUser() != null ? m.getUser().getId() : null)
			.filter(id -> id != null)
			.collect(Collectors.toSet());
		Map<Long, PresentedUser> presented = userPort.presentUsers(candIds, actor);
		return mapper.leavePreview(groupId, GroupRole.OWNER, true, false, others, presented);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public LeaveTxResult leave(@Nullable CurrentUser actor, long groupId, LeaveRequest request) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		List<Long> lockIds = new ArrayList<>();
		lockIds.add(ctx.userId());
		if (request != null && request.successorUserId() != null) {
			lockIds.add(request.successorUserId());
		}
		Map<Long, User> locked = userPort.lockUsersAsc(lockIds).stream()
			.collect(Collectors.toMap(User::getId, Function.identity()));
		User actorUser = locked.get(ctx.userId());

		Group group = groupRepo.findByIdForUpdate(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		List<GroupMember> active = memberRepo.findActiveMembersForUpdate(groupId);
		GroupMember self = active.stream()
			.filter(m -> m.getUser() != null && Long.valueOf(ctx.userId()).equals(m.getUser().getId()))
			.findFirst()
			.orElse(null);

		permissions.requireLeave(group, self != null ? self.getRole() : null);
		Instant now = clock.instant();

		if (self.getRole() != GroupRole.OWNER) {
			self.depart(now);
			memberRepo.flush();
			return new LeaveTxResult(mapper.left(groupId, false, null), null, null, null);
		}

		List<GroupMember> others = active.stream()
			.filter(m -> !m.getId().equals(self.getId()))
			.toList();
		if (others.isEmpty()) {
			if (request == null || !Boolean.TRUE.equals(request.confirmDelete())) {
				throw new BusinessException(CommonErrorCode.CONFLICT, "Vui lòng xác nhận xóa nhóm khi bạn là thành viên cuối cùng");
			}
			group.softDelete();
			self.depart(now);
			groupRepo.flush();
			memberRepo.flush();
			return new LeaveTxResult(mapper.left(groupId, true, null), null, null, null);
		}

		Long successorUid = request != null ? request.successorUserId() : null;
		if (successorUid == null || successorUid == ctx.userId()) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Chủ nhóm phải chọn người kế nhiệm trước khi rời nhóm");
		}
		GroupMember successor = others.stream()
			.filter(m -> m.getUser() != null && Long.valueOf(successorUid).equals(m.getUser().getId()))
			.findFirst()
			.orElseThrow(() -> new BusinessException(CommonErrorCode.CONFLICT, "Người kế nhiệm không còn là thành viên hợp lệ"));

		// Strict partial-unique flush order: demote -> flush -> promote -> flush -> depart
		self.demoteOwnerToMember();
		memberRepo.flush();
		successor.promoteToOwner();
		memberRepo.flush();
		self.depart(now);
		memberRepo.flush();

		User newOwnerUser = locked.get(successorUid);
		return new LeaveTxResult(
			mapper.left(groupId, false, successorUid),
			group,
			actorUser,
			newOwnerUser);
	}
}
