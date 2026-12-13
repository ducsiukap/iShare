package vn.ishare.group.service.impl;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.response.GroupMemberPage;
import vn.ishare.group.dto.response.GroupMemberView;
import vn.ishare.group.entity.Group;
import vn.ishare.group.entity.GroupMember;
import vn.ishare.group.enums.GroupMemberAction;
import vn.ishare.group.enums.GroupModState;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.group.mapper.GroupMemberMapper;
import vn.ishare.group.repository.GroupMemberRepository;
import vn.ishare.group.repository.GroupRepository;
import vn.ishare.group.service.interfaces.MembershipQueryService;
import vn.ishare.group.spi.GroupUserPort;
import vn.ishare.group.spi.GroupUserPort.ActorContext;
import vn.ishare.group.spi.GroupUserPort.PresentedUser;
import vn.ishare.user.enums.AccountStatus;

@Service
public class MembershipQueryServiceImpl implements MembershipQueryService {

	private static final int PAGE_SIZE = 20;

	private final GroupRepository groupRepo;
	private final GroupMemberRepository memberRepo;
	private final GroupUserPort userPort;
	private final GroupFeaturePolicy featurePolicy;
	private final GroupReadPolicy readPolicy;
	private final GroupMemberMapper mapper;

	public MembershipQueryServiceImpl(
		GroupRepository groupRepo,
		GroupMemberRepository memberRepo,
		GroupUserPort userPort,
		GroupFeaturePolicy featurePolicy,
		GroupReadPolicy readPolicy,
		GroupMemberMapper mapper) {
		this.groupRepo = groupRepo;
		this.memberRepo = memberRepo;
		this.userPort = userPort;
		this.featurePolicy = featurePolicy;
		this.readPolicy = readPolicy;
		this.mapper = mapper;
	}

	@Override
	@Transactional(readOnly = true)
	public GroupMemberPage members(@Nullable CurrentUser viewer, long groupId, @Nullable String cursor) {
		ActorContext ctx = userPort.optionalViewer(viewer).orElse(null);
		featurePolicy.requireEnabledOrAdmin(ctx);

		Group group = groupRepo.findById(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupRole viewerRole = ctx != null ? memberRepo.findActiveRole(groupId, ctx.userId()).orElse(null) : null;
		readPolicy.requireNormalRead(ctx, group, viewerRole);

		PageRequest pageReq = PageRequest.of(0, PAGE_SIZE + 1);
		List<GroupMember> rows;
		if (cursor == null || cursor.isBlank()) {
			rows = memberRepo.pageActiveMembersFirst(groupId, pageReq);
		} else {
			try {
				String decoded = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
				String[] parts = decoded.split("\\|", 3);
				if (parts.length != 3) {
					throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Con trỏ phân trang không hợp lệ");
				}
				int rank = Integer.parseInt(parts[0]);
				Instant joinedAt = Instant.parse(parts[1]);
				long id = Long.parseLong(parts[2]);
				rows = memberRepo.pageActiveMembersAfter(groupId, rank, joinedAt, id, pageReq);
			} catch (IllegalArgumentException | java.time.format.DateTimeParseException ex) {
				throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Con trỏ phân trang không hợp lệ");
			}
		}

		boolean hasMore = rows.size() > PAGE_SIZE;
		List<GroupMember> pageRows = hasMore ? rows.subList(0, PAGE_SIZE) : rows;
		Set<Long> userIds = pageRows.stream()
			.map(m -> m.getUser() != null ? m.getUser().getId() : null)
			.filter(id -> id != null)
			.collect(Collectors.toSet());
		Map<Long, PresentedUser> presented = userPort.presentUsers(userIds, viewer);
		long viewerUid = ctx != null ? ctx.userId() : -1L;
		String nextCursor = null;
		if (hasMore) {
			GroupMember last = pageRows.getLast();
			String raw = roleRank(last.getRole()) + "|" + last.getJoinedAt() + "|" + last.getId();
			nextCursor = Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
		}
		return mapper.page(pageRows, presented, group, viewerRole, viewerUid, nextCursor);
	}

	private static int roleRank(GroupRole role) {
		return switch (role) {
			case OWNER -> 0;
			case GROUP_MOD -> 1;
			case MEMBER -> 2;
		};
	}
}
