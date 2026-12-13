package vn.ishare.group.service.impl;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.response.GroupDirectoryPage;
import vn.ishare.group.dto.response.GroupView;
import vn.ishare.group.entity.Group;
import vn.ishare.group.enums.GroupAction;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.group.mapper.GroupDirectoryMapper;
import vn.ishare.group.mapper.GroupViewMapper;
import vn.ishare.group.repository.GroupJoinRequestRepository;
import vn.ishare.group.repository.GroupMemberRepository;
import vn.ishare.group.repository.GroupRepository;
import vn.ishare.group.service.interfaces.GroupQueryService;
import vn.ishare.group.spi.GroupUserPort;
import vn.ishare.group.spi.GroupUserPort.ActorContext;
import vn.ishare.post.service.interfaces.PostQueryService;
import vn.ishare.post.service.interfaces.PostQueryService.GroupPostPage;

@Service
public class GroupQueryServiceImpl implements GroupQueryService {

	private static final int DEFAULT_PAGE_SIZE = 20;
	private static final int MAX_PAGE_SIZE = 50;

	private final GroupRepository groupRepo;
	private final GroupMemberRepository memberRepo;
	private final GroupJoinRequestRepository joinRequestRepo;
	private final GroupUserPort userPort;
	private final GroupFeaturePolicy featurePolicy;
	private final GroupReadPolicy readPolicy;
	private final PostQueryService postQueryService;
	private final GroupDirectoryMapper directoryMapper;
	private final GroupViewMapper viewMapper;

	public GroupQueryServiceImpl(
		GroupRepository groupRepo,
		GroupMemberRepository memberRepo,
		GroupJoinRequestRepository joinRequestRepo,
		GroupUserPort userPort,
		GroupFeaturePolicy featurePolicy,
		GroupReadPolicy readPolicy,
		PostQueryService postQueryService,
		GroupDirectoryMapper directoryMapper,
		GroupViewMapper viewMapper) {
		this.groupRepo = groupRepo;
		this.memberRepo = memberRepo;
		this.joinRequestRepo = joinRequestRepo;
		this.userPort = userPort;
		this.featurePolicy = featurePolicy;
		this.readPolicy = readPolicy;
		this.postQueryService = postQueryService;
		this.directoryMapper = directoryMapper;
		this.viewMapper = viewMapper;
	}

	@Override
	@Transactional(readOnly = true)
	public GroupDirectoryPage directory(@Nullable CurrentUser viewer, @Nullable String cursor, int limit) {
		// Directory is explicitly exempt from GROUP_ENABLED (FR-M11-17.07)
		ActorContext ctx = userPort.optionalViewer(viewer).orElse(null);
		int bounded = Math.min(Math.max(limit <= 0 ? DEFAULT_PAGE_SIZE : limit, 1), MAX_PAGE_SIZE);

		Instant cursorTime = null;
		Long cursorId = null;
		if (cursor != null && !cursor.isBlank()) {
			try {
				String decoded = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
				String[] parts = decoded.split("\\|", 2);
				if (parts.length != 2) {
					throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Con trỏ phân trang không hợp lệ");
				}
				cursorTime = Instant.parse(parts[0]);
				cursorId = Long.parseLong(parts[1]);
			} catch (IllegalArgumentException | java.time.format.DateTimeParseException ex) {
				throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Con trỏ phân trang không hợp lệ");
			}
		}

		Long viewerId = ctx != null ? ctx.userId() : null;
		PageRequest pageReq = PageRequest.of(0, bounded + 1);
		List<Group> rows;
		if (viewerId == null) {
			rows = cursorTime == null
				? groupRepo.visiblePublicFirstPage(pageReq)
				: groupRepo.visiblePublicAfterCursor(cursorTime, cursorId, pageReq);
		} else {
			rows = cursorTime == null
				? groupRepo.visibleForViewerFirstPage(viewerId, pageReq)
				: groupRepo.visibleForViewerAfterCursor(viewerId, cursorTime, cursorId, pageReq);
		}
		boolean hasMore = rows.size() > bounded;
		List<Group> pageRows = hasMore ? rows.subList(0, bounded) : rows;

		if (pageRows.isEmpty()) {
			return new GroupDirectoryPage(List.of(), null);
		}

		List<Long> groupIds = pageRows.stream().map(Group::getId).toList();
		Map<Long, Long> counts = new HashMap<>();
		for (Object[] row : memberRepo.countActiveByGroupIds(groupIds)) {
			counts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
		}

		Map<Long, GroupRole> viewerRoles = new HashMap<>();
		if (viewerId != null) {
			for (Object[] row : memberRepo.findActiveRolesForViewer(groupIds, viewerId)) {
				viewerRoles.put(((Number) row[0]).longValue(), (GroupRole) row[1]);
			}
		}

		String nextCursor = null;
		if (hasMore) {
			Group last = pageRows.getLast();
			String raw = last.getCreatedAt().toString() + "|" + last.getId();
			nextCursor = Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
		}
		return directoryMapper.page(pageRows, counts, viewerRoles, nextCursor);
	}

	@Override
	@Transactional(readOnly = true)
	public GroupView view(@Nullable CurrentUser viewer, long groupId, @Nullable String cursor) {
		ActorContext ctx = userPort.optionalViewer(viewer).orElse(null);
		featurePolicy.requireEnabledOrAdmin(ctx);

		Group group = groupRepo.findById(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupRole role = ctx != null ? memberRepo.findActiveRole(groupId, ctx.userId()).orElse(null) : null;
		readPolicy.requireNormalRead(ctx, group, role);

		boolean hasPending = ctx != null && role == null
			&& joinRequestRepo.existsPendingForUser(groupId, ctx.userId());
		List<GroupAction> actions = readPolicy.allowedActions(ctx, group, role, hasPending);
		GroupPostPage postPage = postQueryService.groupPage(viewer, groupId, cursor, DEFAULT_PAGE_SIZE);

		return viewMapper.map(group, role, postPage, actions);
	}
}
