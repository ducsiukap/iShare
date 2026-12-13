package vn.ishare.group.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.group.enums.GroupJoinRequestStatus;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(
	name = "group_join_requests",
	indexes = {
		@Index(name = "ix_group_join_requests_group_status", columnList = "group_id, requester_id, status")
	}
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GroupJoinRequest {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "answer", nullable = true, columnDefinition = "text")
	private @Nullable String answer;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private GroupJoinRequestStatus status;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "requester_id", nullable = false)
	private @Nullable User requester;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "group_id", nullable = false)
	private @Nullable Group group;

	public GroupJoinRequest(
		@Nullable String answer,
		GroupJoinRequestStatus status,
		User requester,
		Group group) {
		Objects.requireNonNull(status, "Trường status không được trống");
		validateRequester(requester);
		validateGroup(group);
		this.answer = answer;
		this.status = status;
		changeRequester(requester);
		changeGroup(group);
	}

	private void validateRequester(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ requester không được trống");
		if (value != null) value.getGroupJoinRequestsByRequester().size();
		if (requester != null) requester.getGroupJoinRequestsByRequester().size();
	}

	public boolean referencesRequester(@Nullable User value) {
		return sameRow(requester, value, User::getId);
	}

	public void changeRequester(@Nullable User value) {
		validateRequester(value);
		if (sameRow(requester, value, User::getId)) {
			if (value != null) value.linkGroupJoinRequestsByRequester(this);
			return;
		}
		User previous = requester;
		requester = value;
		if (previous != null) previous.unlinkGroupJoinRequestsByRequester(this);
		if (value != null) value.linkGroupJoinRequestsByRequester(this);
	}

	private void validateGroup(@Nullable Group value) {
		Objects.requireNonNull(value, "Quan hệ group không được trống");
		if (value != null) value.getJoinRequests().size();
		if (group != null) group.getJoinRequests().size();
	}

	public boolean referencesGroup(@Nullable Group value) {
		return sameRow(group, value, Group::getId);
	}

	public void changeGroup(@Nullable Group value) {
		validateGroup(value);
		if (sameRow(group, value, Group::getId)) {
			if (value != null) value.linkJoinRequests(this);
			return;
		}
		Group previous = group;
		group = value;
		if (previous != null) previous.unlinkJoinRequests(this);
		if (value != null) value.linkJoinRequests(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}

	public static GroupJoinRequest create(
		@Nullable String answer,
		GroupJoinRequestStatus status,
		User requester,
		Group group) {
		GroupJoinRequest r = new GroupJoinRequest();
		r.answer = answer;
		r.status = Objects.requireNonNull(status, "Trường status không được trống");
		r.requester = Objects.requireNonNull(requester, "Quan hệ requester không được trống");
		r.group = Objects.requireNonNull(group, "Quan hệ group không được trống");
		return r;
	}

	public void approve() {
		if (this.status != GroupJoinRequestStatus.PENDING) {
			throw new IllegalStateException("Yêu cầu không ở trạng thái chờ duyệt");
		}
		this.status = GroupJoinRequestStatus.APPROVED;
	}

	public void reject() {
		if (this.status != GroupJoinRequestStatus.PENDING) {
			throw new IllegalStateException("Yêu cầu không ở trạng thái chờ duyệt");
		}
		this.status = GroupJoinRequestStatus.REJECTED;
	}

	public void withdraw() {
		if (this.status != GroupJoinRequestStatus.PENDING) {
			throw new IllegalStateException("Yêu cầu không ở trạng thái chờ duyệt");
		}
		this.status = GroupJoinRequestStatus.WITHDRAWN;
	}
}
