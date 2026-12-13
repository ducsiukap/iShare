package vn.ishare.group.service.impl;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.group.dto.internal.SuccessionOutcome;
import vn.ishare.group.dto.internal.SuccessionOutcome.GroupTransfer;
import vn.ishare.group.dto.internal.SuccessionOutcome.Kind;
import vn.ishare.group.entity.Group;
import vn.ishare.group.entity.GroupMember;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.group.repository.GroupMemberRepository;
import vn.ishare.group.repository.GroupRepository;
import vn.ishare.group.service.interfaces.OwnerSuccessionService;

@Service
public class OwnerSuccessionServiceImpl implements OwnerSuccessionService {

	private final GroupRepository groupRepo;
	private final GroupMemberRepository memberRepo;

	public OwnerSuccessionServiceImpl(GroupRepository groupRepo, GroupMemberRepository memberRepo) {
		this.groupRepo = groupRepo;
		this.memberRepo = memberRepo;
	}

	@Override
	@Transactional(readOnly = true)
	public List<Long> planOwnerUnavailable(long userId) {
		return memberRepo.findOwnedGroupIds(userId);
	}

	/**
	 * Internal AUT-M11-002 succession: bypasses GROUP_ENABLED and LOCKED gates.
	 * Keeps old Owner as current MEMBER (leftAt = null) per FR-M11-11.05.
	 */
	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public SuccessionOutcome applyOwnerUnavailable(long userId, Instant now) {
		List<Long> ownedGroupIds = memberRepo.findOwnedGroupIds(userId);
		List<GroupTransfer> transfers = new ArrayList<>(ownedGroupIds.size());
		for (long gid : ownedGroupIds) {
			Group group = groupRepo.findByIdForUpdate(gid).orElse(null);
			if (group == null || group.isDeleted()) {
				transfers.add(new GroupTransfer(gid, Kind.ALREADY_CHANGED, null, null));
				continue;
			}
			List<GroupMember> active = memberRepo.findActiveMembersForUpdate(gid);
			List<GroupMember> owners = active.stream()
				.filter(m -> m.getRole() == GroupRole.OWNER)
				.toList();
			if (owners.size() != 1 || owners.getFirst().getUser() == null
				|| !Long.valueOf(userId).equals(owners.getFirst().getUser().getId())) {
				transfers.add(new GroupTransfer(gid, Kind.ALREADY_CHANGED, null, null));
				continue;
			}
			GroupMember oldOwner = owners.getFirst();
			List<GroupMember> others = active.stream()
				.filter(m -> m.getRole() != GroupRole.OWNER)
				.toList();
			if (others.isEmpty()) {
				group.softDelete();
				groupRepo.flush();
				transfers.add(new GroupTransfer(gid, Kind.GROUP_DELETED, group, null));
				continue;
			}

			CandidateResolution resolution = resolveCandidate(others);
			if (resolution.kind() == Kind.REQUIRES_DECISION || resolution.candidate() == null) {
				transfers.add(new GroupTransfer(gid, Kind.REQUIRES_DECISION, group, null));
				continue;
			}
			GroupMember nextOwner = resolution.candidate();
			oldOwner.demoteOwnerToMember();
			memberRepo.flush();
			nextOwner.promoteToOwner();
			memberRepo.flush();
			transfers.add(new GroupTransfer(gid, Kind.TRANSFERRED, group, nextOwner.getUser()));
		}
		return new SuccessionOutcome(List.copyOf(transfers));
	}

	/**
	 * GAP-SC-M11-001 seam: prefers earliest modAppointedAt among GROUP_MODs,
	 * then earliest joinedAt among MEMBERs; returns REQUIRES_DECISION on exact timestamp tie.
	 */
	public static CandidateResolution resolveCandidate(List<GroupMember> candidates) {
		List<GroupMember> mods = candidates.stream()
			.filter(m -> m.getRole() == GroupRole.GROUP_MOD)
			.toList();
		List<GroupMember> pool = mods.isEmpty()
			? candidates.stream().filter(m -> m.getRole() == GroupRole.MEMBER).toList()
			: mods;
		if (pool.isEmpty()) {
			return new CandidateResolution(Kind.REQUIRES_DECISION, null);
		}
		Comparator<GroupMember> bySeniority = Comparator.comparing(m -> seniorityTimestamp(m, !mods.isEmpty()));
		List<GroupMember> sorted = pool.stream().sorted(bySeniority).toList();
		if (sorted.size() > 1) {
			Instant firstTs = seniorityTimestamp(sorted.get(0), !mods.isEmpty());
			Instant secondTs = seniorityTimestamp(sorted.get(1), !mods.isEmpty());
			if (firstTs.equals(secondTs)) {
				return new CandidateResolution(Kind.REQUIRES_DECISION, null);
			}
		}
		return new CandidateResolution(Kind.TRANSFERRED, sorted.getFirst());
	}

	private static Instant seniorityTimestamp(GroupMember m, boolean modPool) {
		return (modPool && m.getModAppointedAt() != null) ? m.getModAppointedAt() : m.getJoinedAt();
	}

	public record CandidateResolution(Kind kind, @Nullable GroupMember candidate) {}
}
