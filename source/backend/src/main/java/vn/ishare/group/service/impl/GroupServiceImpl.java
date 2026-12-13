package vn.ishare.group.service.impl;

import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.internal.SettingsOutcome;
import vn.ishare.group.dto.internal.SettingsPlan;
import vn.ishare.group.dto.request.CreateGroupRequest;
import vn.ishare.group.dto.request.GroupSettingsRequest;
import vn.ishare.group.dto.response.CreatedGroupView;
import vn.ishare.group.dto.response.GroupDeletionView;
import vn.ishare.group.dto.response.GroupSettingsView;
import vn.ishare.group.entity.Group;
import vn.ishare.group.entity.GroupJoinRequest;
import vn.ishare.group.entity.GroupMember;
import vn.ishare.group.enums.GroupModState;
import vn.ishare.group.enums.GroupPrivacy;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.group.mapper.GroupMapper;
import vn.ishare.group.repository.GroupJoinRequestRepository;
import vn.ishare.group.repository.GroupMemberRepository;
import vn.ishare.group.repository.GroupRepository;
import vn.ishare.group.service.interfaces.GroupService;
import vn.ishare.group.spi.GroupUserPort;
import vn.ishare.group.spi.GroupUserPort.ActorContext;
import vn.ishare.user.entity.User;

@Service
public class GroupServiceImpl implements GroupService {

	private static final int MAX_GROUPS_PER_24H = 5;
	private static final Duration QUOTA_WINDOW = Duration.ofHours(24);

	private final GroupRepository groupRepo;
	private final GroupMemberRepository memberRepo;
	private final GroupJoinRequestRepository joinRequestRepo;
	private final GroupUserPort userPort;
	private final GroupFeaturePolicy featurePolicy;
	private final GroupPermissions permissions;
	private final InviteLinkFactory inviteLinkFactory;
	private final GroupMapper mapper;
	private final EntityManager em;
	private final Clock clock;

	public GroupServiceImpl(
		GroupRepository groupRepo,
		GroupMemberRepository memberRepo,
		GroupJoinRequestRepository joinRequestRepo,
		GroupUserPort userPort,
		GroupFeaturePolicy featurePolicy,
		GroupPermissions permissions,
		InviteLinkFactory inviteLinkFactory,
		GroupMapper mapper,
		EntityManager em,
		Clock clock) {
		this.groupRepo = groupRepo;
		this.memberRepo = memberRepo;
		this.joinRequestRepo = joinRequestRepo;
		this.userPort = userPort;
		this.featurePolicy = featurePolicy;
		this.permissions = permissions;
		this.inviteLinkFactory = inviteLinkFactory;
		this.mapper = mapper;
		this.em = em;
		this.clock = clock;
	}

	@Override
	@Transactional
	public CreatedGroupView create(@Nullable CurrentUser actor, CreateGroupRequest request) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		User creator = userPort.lockUser(ctx.userId());
		Instant now = clock.instant();
		Instant windowStart = now.minus(QUOTA_WINDOW);
		long createdCount = groupRepo.countCreatedInWindow(ctx.userId(), windowStart, now);
		if (createdCount >= MAX_GROUPS_PER_24H) {
			Instant oldest = groupRepo.oldestCreatedInWindow(ctx.userId(), windowStart, now).orElse(now);
			long remainingSeconds = Math.max(1L, Duration.between(now, oldest.plus(QUOTA_WINDOW)).toSeconds());
			throw new BusinessException(CommonErrorCode.RATE_LIMITED, "Bạn đã đạt giới hạn tạo 5 nhóm trong 24 giờ")
				.with("retryAfterSeconds", remainingSeconds);
		}

		String question = normalizeQuestion(request.joinQuestion());
		String code = inviteLinkFactory.newPermanentCode();
		Group group = Group.create(
			request.name(),
			request.description(),
			request.privacy(),
			question,
			Boolean.TRUE.equals(request.isPreApprovalOn()),
			Boolean.TRUE.equals(request.isAnonymousOn()),
			now,
			false,
			GroupModState.NORMAL,
			code,
			creator);
		groupRepo.saveAndFlush(group);

		GroupMember ownerMember = GroupMember.create(GroupRole.OWNER, now, null, creator, group);
		memberRepo.saveAndFlush(ownerMember);

		return mapper.created(group, ownerMember);
	}

	@Override
	@Transactional(readOnly = true)
	public GroupSettingsView getSettings(@Nullable CurrentUser actor, long groupId) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		Group group = groupRepo.findById(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupRole role = memberRepo.findActiveRole(groupId, ctx.userId()).orElse(null);
		permissions.requireOwner(group, role);
		return mapper.settings(group, 0);
	}

	@Override
	@Transactional(readOnly = true)
	public SettingsPlan planSettings(@Nullable CurrentUser actor, long groupId, GroupSettingsRequest request) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		Group group = groupRepo.findById(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupRole role = memberRepo.findActiveRole(groupId, ctx.userId()).orElse(null);
		permissions.requireOwnerWrite(group, role);

		String normalizedQuestion = normalizeQuestion(request.joinQuestion());
		boolean becomesInstantJoin = request.privacy() == GroupPrivacy.PUBLIC && normalizedQuestion == null;
		if (!becomesInstantJoin) {
			return new SettingsPlan(groupId, List.of(), List.of());
		}

		List<Object[]> keys = joinRequestRepo.findPendingKeys(groupId);
		List<Long> reqIds = new ArrayList<>(keys.size());
		List<Long> requesterIds = new ArrayList<>(keys.size());
		for (Object[] row : keys) {
			reqIds.add(((Number) row[0]).longValue());
			requesterIds.add(((Number) row[1]).longValue());
		}
		return new SettingsPlan(groupId, List.copyOf(reqIds), List.copyOf(requesterIds));
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public SettingsOutcome updateSettings(
		@Nullable CurrentUser actor,
		long groupId,
		GroupSettingsRequest request,
		SettingsPlan plan) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		List<Long> userIdsToLock = new ArrayList<>(plan.requesterIds().size() + 1);
		userIdsToLock.add(ctx.userId());
		userIdsToLock.addAll(plan.requesterIds());
		List<Long> distinctSortedIds = userIdsToLock.stream().distinct().sorted().toList();
		Map<Long, User> lockedUsers = userPort.lockUsersAsc(distinctSortedIds).stream()
			.collect(Collectors.toMap(User::getId, Function.identity()));

		Group group = groupRepo.findByIdForUpdate(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupRole role = memberRepo.findActiveRole(groupId, ctx.userId()).orElse(null);
		permissions.requireOwnerWrite(group, role);

		String normalizedQuestion = normalizeQuestion(request.joinQuestion());
		boolean becomesInstantJoin = request.privacy() == GroupPrivacy.PUBLIC && normalizedQuestion == null;

		List<User> admittedUsers = new ArrayList<>();
		if (becomesInstantJoin) {
			List<GroupJoinRequest> pending = joinRequestRepo.findPendingForUpdate(groupId);
			List<Long> actualRequestIds = pending.stream().map(GroupJoinRequest::getId).toList();
			if (!Objects.equals(actualRequestIds, plan.requestIds())) {
				throw new BusinessException(CommonErrorCode.CONFLICT, "Danh sách yêu cầu chờ duyệt đã thay đổi, vui lòng thử lại");
			}
			Instant now = clock.instant();
			List<GroupMember> newMembers = new ArrayList<>(pending.size());
			for (GroupJoinRequest req : pending) {
				long reqUserId = req.getRequester() != null && req.getRequester().getId() != null
					? req.getRequester().getId() : 0L;
				User reqUser = lockedUsers.get(reqUserId);
				if (reqUser == null) {
					throw new BusinessException(CommonErrorCode.CONFLICT, "Danh sách người yêu cầu đã thay đổi, vui lòng thử lại");
				}
				req.approve();
				if (memberRepo.findActiveRole(groupId, reqUserId).isEmpty()) {
					newMembers.add(GroupMember.create(GroupRole.MEMBER, now, null, reqUser, group));
					admittedUsers.add(reqUser);
				}
			}
			if (!newMembers.isEmpty()) {
				memberRepo.saveAll(newMembers);
			}
		} else if (!plan.requestIds().isEmpty()) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Trạng thái cài đặt nhóm đã thay đổi, vui lòng thử lại");
		}

		group.updateSettings(
			request.name(),
			request.description(),
			request.privacy(),
			Boolean.TRUE.equals(request.isPreApprovalOn()),
			Boolean.TRUE.equals(request.isAnonymousOn()),
			normalizedQuestion);
		groupRepo.flush();

		return new SettingsOutcome(
			mapper.settings(group, admittedUsers.size()),
			group,
			List.copyOf(admittedUsers));
	}

	@Override
	@Transactional
	public GroupDeletionView delete(@Nullable CurrentUser actor, long groupId) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		userPort.lockUser(ctx.userId());
		Group group = groupRepo.findByIdForUpdate(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupRole role = memberRepo.findActiveRole(groupId, ctx.userId()).orElse(null);
		permissions.requireOwnerWrite(group, role);

		group.softDelete();
		groupRepo.flush();
		return mapper.deleted(group);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void applyModeration(long groupId, GroupModState targetState) {
		Group group = groupRepo.findByIdForUpdate(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		if (group.isDeleted()) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Nhóm đã bị xóa");
		}
		if (group.getModState() == GroupModState.HIDDEN && targetState != GroupModState.HIDDEN) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Không thể mở lại nhóm đã bị ẩn");
		}
		group.applyModeration(targetState);
		groupRepo.flush();
	}

	private static @Nullable String normalizeQuestion(@Nullable String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		return raw;
	}
}
