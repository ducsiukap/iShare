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
import vn.ishare.group.dto.response.GroupInviteLinkView;
import vn.ishare.group.dto.response.InvitePreview;
import vn.ishare.group.dto.response.InviteReceipt;
import vn.ishare.group.entity.Group;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.group.mapper.InviteMapper;
import vn.ishare.group.repository.GroupMemberRepository;
import vn.ishare.group.repository.GroupRepository;
import vn.ishare.group.service.interfaces.GroupInviteService;
import vn.ishare.group.spi.GroupUserPort;
import vn.ishare.group.spi.GroupUserPort.ActorContext;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.AccountStatus;

@Service
public class GroupInviteServiceImpl implements GroupInviteService {

	private final GroupRepository groupRepo;
	private final GroupMemberRepository memberRepo;
	private final GroupUserPort userPort;
	private final GroupFeaturePolicy featurePolicy;
	private final GroupPermissions permissions;
	private final InviteMapper mapper;

	public GroupInviteServiceImpl(
		GroupRepository groupRepo,
		GroupMemberRepository memberRepo,
		GroupUserPort userPort,
		GroupFeaturePolicy featurePolicy,
		GroupPermissions permissions,
		InviteMapper mapper) {
		this.groupRepo = groupRepo;
		this.memberRepo = memberRepo;
		this.userPort = userPort;
		this.featurePolicy = featurePolicy;
		this.permissions = permissions;
		this.mapper = mapper;
	}

	@Override
	@Transactional
	public GroupInviteLinkView getLink(@Nullable CurrentUser actor, long groupId) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		Group group = groupRepo.findByIdForUpdate(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupRole role = memberRepo.findActiveRole(groupId, ctx.userId()).orElse(null);
		permissions.requireMemberInvite(group, role);
		return mapper.link(group);
	}

	@Override
	@Transactional(readOnly = true)
	public InvitePreview preview(@Nullable CurrentUser viewer, String code) {
		ActorContext ctx = userPort.optionalViewer(viewer).orElse(null);
		featurePolicy.requireEnabledOrAdmin(ctx);

		Group group = groupRepo.findByInviteLink(code)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Liên kết mời không tồn tại"));
		permissions.requireVisibleGroup(group);
		return mapper.preview(group);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public InviteTxResult prepareInvite(@Nullable CurrentUser actor, long groupId, long recipientId) {
		ActorContext ctx = userPort.requireActiveActor(actor);
		featurePolicy.requireEnabledOrAdmin(ctx);

		Map<Long, User> locked = userPort.lockUsersAsc(List.of(ctx.userId(), recipientId)).stream()
			.collect(Collectors.toMap(User::getId, Function.identity()));
		User actorUser = locked.get(ctx.userId());
		User recipientUser = locked.get(recipientId);
		if (recipientUser.getStatus() == AccountStatus.DELETED) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy người nhận");
		}

		Group group = groupRepo.findByIdForUpdate(groupId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy nhóm"));
		GroupRole role = memberRepo.findActiveRole(groupId, ctx.userId()).orElse(null);
		permissions.requireMemberInvite(group, role);

		return new InviteTxResult(
			mapper.receipt(groupId, recipientId),
			group,
			actorUser,
			recipientUser);
	}
}
