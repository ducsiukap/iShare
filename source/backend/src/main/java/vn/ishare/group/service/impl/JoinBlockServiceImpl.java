package vn.ishare.group.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.response.JoinBlockPage;
import vn.ishare.group.dto.response.JoinBlockRow;
import vn.ishare.group.dto.response.JoinBlockView;
import vn.ishare.group.entity.Group;
import vn.ishare.group.entity.GroupJoinBlock;
import vn.ishare.group.entity.GroupJoinRequest;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.group.mapper.JoinBlockMapper;
import vn.ishare.group.repository.GroupJoinBlockRepository;
import vn.ishare.group.repository.GroupJoinRequestRepository;
import vn.ishare.group.repository.GroupMemberRepository;
import vn.ishare.group.repository.GroupRepository;
import vn.ishare.group.service.interfaces.JoinBlockService;
import vn.ishare.group.spi.GroupUserPort;
import vn.ishare.group.spi.GroupUserPort.ActorContext;
import vn.ishare.group.spi.GroupUserPort.PresentedUser;
import vn.ishare.user.entity.User;

@Service
public class JoinBlockServiceImpl implements JoinBlockService {

	private static final int PAGE_SIZE = 20;

	private final GroupRepository groupRepo;
	private final GroupMemberRepository memberRepo;
	private final GroupJoinBlockRepository blockRepo;
	private final GroupJoinRequestRepository joinRequestRepo;
	private final GroupUserPort userPort;
	private final GroupFeaturePolicy featurePolicy;
	private final GroupPermissions permissions;
	private final JoinBlockMapper mapper;

	public JoinBlockServiceImpl(
		GroupRepository groupRepo,
		GroupMemberRepository memberRepo,
		GroupJoinBlockRepository blockRepo,
		GroupJoinRequestRepository joinRequestRepo,
		GroupUserPort userPort,
		GroupFeaturePolicy featurePolicy,
		GroupPermissions permissions,
		JoinBlockMapper mapper) {
		this.groupRepo = groupRepo;
		this.memberRepo = memberRepo;
		this.blockRepo = blockRepo;
		this.joinRequestRepo = joinRequestRepo;
		this.userPort = userPort;
		this.featurePolicy = featurePolicy;
		this.permissions = permissions;
		this.mapper = mapper;
	}

	@Override
	@Transactional(readOnly = true)
	public JoinBlockPage list(@Nullable CurrentUser actor, long groupId, @Nullable String cursor) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		Group group = groupRepo.findById(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupRole role = memberRepo.findActiveRole(groupId, ctx.userId()).orElse(null);
		permissions.requireBlocksRead(group, role);

		Long cursorId = null;
		if (cursor != null && !cursor.isBlank()) {
			try {
				cursorId = Long.parseLong(cursor);
			} catch (NumberFormatException ex) {
				throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Con trỏ phân trang không hợp lệ");
			}
		}

		PageRequest req = PageRequest.of(0, PAGE_SIZE + 1);
		List<GroupJoinBlock> rows = cursorId == null
			? blockRepo.pageFirst(groupId, req)
			: blockRepo.pageAfter(groupId, cursorId, req);

		boolean hasMore = rows.size() > PAGE_SIZE;
		List<GroupJoinBlock> pageRows = hasMore ? rows.subList(0, PAGE_SIZE) : rows;
		Set<Long> userIds = pageRows.stream()
			.map(b -> b.getBlockedUser() != null ? b.getBlockedUser().getId() : null)
			.filter(id -> id != null)
			.collect(Collectors.toSet());
		Map<Long, PresentedUser> presented = userPort.presentUsers(userIds, actor);
		String nextCursor = hasMore ? String.valueOf(pageRows.getLast().getId()) : null;
		return mapper.page(pageRows, presented, nextCursor);
	}

	@Override
	@Transactional
	public JoinBlockView setBlocked(@Nullable CurrentUser actor, long groupId, long targetUserId, boolean blocked) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		Map<Long, User> locked = userPort.lockUsersAsc(List.of(ctx.userId(), targetUserId)).stream()
			.collect(Collectors.toMap(User::getId, Function.identity()));
		User targetUser = locked.get(targetUserId);

		Group group = groupRepo.findByIdForUpdate(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupRole role = memberRepo.findActiveRole(groupId, ctx.userId()).orElse(null);
		permissions.requireBlocksWrite(group, role);

		if (ctx.userId() == targetUserId) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Không thể tự chặn chính mình");
		}

		if (blocked) {
			if (memberRepo.findActiveRole(groupId, targetUserId).isPresent()) {
				throw new BusinessException(CommonErrorCode.CONFLICT, "Người dùng hiện đang là thành viên nhóm");
			}
			if (!joinRequestRepo.hasRequesterHistory(groupId, targetUserId)) {
				throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Chỉ có thể chặn người đã từng gửi yêu cầu tham gia nhóm");
			}
			if (blockRepo.findByGroupAndUser(groupId, targetUserId).isEmpty()) {
				blockRepo.saveAndFlush(GroupJoinBlock.create(targetUser, group));
			}
			GroupJoinRequest pending = joinRequestRepo.findPendingForUserForUpdate(groupId, targetUserId).orElse(null);
			if (pending != null) {
				pending.reject();
				joinRequestRepo.flush();
			}
		} else {
			blockRepo.findByGroupAndUser(groupId, targetUserId).ifPresent(blockRepo::delete);
		}

		return mapper.state(groupId, targetUserId, blocked);
	}
}
