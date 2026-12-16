package vn.ishare.group.service.impl;

import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.group.entity.Group;
import vn.ishare.group.enums.GroupModState;
import vn.ishare.group.enums.GroupPrivacy;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.group.repository.GroupMemberRepository;
import vn.ishare.group.repository.GroupRepository;
import vn.ishare.post.spi.GroupPostPolicy;

@Service
@Primary
public class GroupPostPolicyImpl implements GroupPostPolicy {

	private final GroupRepository groupRepo;
	private final GroupMemberRepository memberRepo;

	public GroupPostPolicyImpl(GroupRepository groupRepo, GroupMemberRepository memberRepo) {
		this.groupRepo = groupRepo;
		this.memberRepo = memberRepo;
	}

	@Override
	@Transactional(readOnly = true)
	public ComposeGrant evaluateCompose(long actorId, @Nullable Long groupId, boolean isAdmin) {
		if (groupId == null) {
			return new ComposeGrant(true, false, false, false);
		}
		Group group = groupRepo.findById(groupId).orElse(null);
		if (!isActiveUnlocked(group)) {
			return new ComposeGrant(false, false, false, false);
		}
		GroupRole role = memberRepo.findActiveRole(groupId, actorId).orElse(null);
		if (role == null) {
			return new ComposeGrant(false, false, false, false);
		}
		return new ComposeGrant(
			true,
			group.isAnonymousOn(),
			group.isPreApprovalOn(),
			role == GroupRole.OWNER);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public boolean lockGroupForPostAccess(long groupId) {
		return groupRepo.findByIdForUpdate(groupId).isPresent();
	}

	@Override
	@Transactional(readOnly = true)
	public ReadGrant evaluateNormalRead(@Nullable Long viewerId, @Nullable Long groupId) {
		if (groupId == null) {
			return new ReadGrant(true, false);
		}
		Group group = groupRepo.findById(groupId).orElse(null);
		if (!isReadableGroup(group)) {
			return new ReadGrant(false, false);
		}
		GroupRole role = viewerId != null ? memberRepo.findActiveRole(groupId, viewerId).orElse(null) : null;
		if (group.getPrivacy() == GroupPrivacy.PRIVATE && role == null) {
			return new ReadGrant(false, false);
		}
		boolean canReveal = role == GroupRole.OWNER || role == GroupRole.GROUP_MOD;
		return new ReadGrant(true, canReveal);
	}

	@Override
	@Transactional(readOnly = true)
	public boolean canEditOwnContent(long actorId, @Nullable Long groupId) {
		if (groupId == null) {
			return true;
		}
		Group group = groupRepo.findById(groupId).orElse(null);
		if (!isActiveUnlocked(group)) {
			return false;
		}
		if (group.getPrivacy() == GroupPrivacy.PUBLIC) {
			return true;
		}
		return memberRepo.findActiveRole(groupId, actorId).isPresent();
	}

	@Override
	@Transactional(readOnly = true)
	public boolean canInteract(@Nullable Long actorId, @Nullable Long groupId) {
		if (groupId == null) {
			return actorId != null;
		}
		if (actorId == null) {
			return false;
		}
		Group group = groupRepo.findById(groupId).orElse(null);
		if (!isActiveUnlocked(group)) {
			return false;
		}
		if (group.getPrivacy() == GroupPrivacy.PUBLIC) {
			return true;
		}
		return memberRepo.findActiveRole(groupId, actorId).isPresent();
	}

	private static boolean isReadableGroup(@Nullable Group group) {
		return group != null && !group.isDeleted() && group.getModState() != GroupModState.HIDDEN;
	}

	private static boolean isActiveUnlocked(@Nullable Group group) {
		return isReadableGroup(group) && group.getModState() != GroupModState.LOCKED;
	}
}
