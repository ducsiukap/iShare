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
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.group.entity.Group;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.post.entity.Post;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(
	name = "group_members",
	indexes = {
		@Index(name = "ix_group_members_active_pair", columnList = "group_id, user_id, left_at"),
		@Index(name = "ix_group_members_active_owner", columnList = "group_id, role, left_at")
	}
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GroupMember {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "role", nullable = false, length = 30)
	private GroupRole role;

	@Column(name = "joined_at", nullable = false, columnDefinition = "timestamptz")
	private Instant joinedAt;

	@Column(name = "mod_appointed_at", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant modAppointedAt;

	@Column(name = "left_at", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant leftAt;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private @Nullable User user;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "group_id", nullable = false)
	private @Nullable Group group;

	@OneToMany(mappedBy = "groupHolder", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Post> postsByGroupHolder = new ArrayList<>();

	public GroupMember(
		GroupRole role,
		Instant joinedAt,
		@Nullable Instant modAppointedAt,
		User user,
		Group group) {
		Objects.requireNonNull(role, "Trường role không được trống");
		Objects.requireNonNull(joinedAt, "Trường joinedAt không được trống");
		validateUser(user);
		validateGroup(group);
		this.role = role;
		this.joinedAt = joinedAt;
		this.modAppointedAt = modAppointedAt;
		changeUser(user);
		changeGroup(group);
	}

	private void validateUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ user không được trống");
		if (value != null) value.getGroupMembersByUser().size();
		if (user != null) user.getGroupMembersByUser().size();
	}

	public boolean referencesUser(@Nullable User value) {
		return sameRow(user, value, User::getId);
	}

	public void changeUser(@Nullable User value) {
		validateUser(value);
		if (sameRow(user, value, User::getId)) {
			if (value != null) value.linkGroupMembersByUser(this);
			return;
		}
		User previous = user;
		user = value;
		if (previous != null) previous.unlinkGroupMembersByUser(this);
		if (value != null) value.linkGroupMembersByUser(this);
	}

	private void validateGroup(@Nullable Group value) {
		Objects.requireNonNull(value, "Quan hệ group không được trống");
		if (value != null) value.getMembers().size();
		if (group != null) group.getMembers().size();
	}

	public boolean referencesGroup(@Nullable Group value) {
		return sameRow(group, value, Group::getId);
	}

	public void changeGroup(@Nullable Group value) {
		validateGroup(value);
		if (sameRow(group, value, Group::getId)) {
			if (value != null) value.linkMembers(this);
			return;
		}
		Group previous = group;
		group = value;
		if (previous != null) previous.unlinkMembers(this);
		if (value != null) value.linkMembers(this);
	}

	public List<Post> getPostsByGroupHolder() {
		return Collections.unmodifiableList(postsByGroupHolder);
	}

	public void addToPostsByGroupHolder(Post value) {
		Objects.requireNonNull(value).changeGroupHolder(this);
	}

	public void removeFromPostsByGroupHolder(Post value) {
		Objects.requireNonNull(value);
		if (value.referencesGroupHolder(this)) value.changeGroupHolder(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkPostsByGroupHolder(Post value) {
		Objects.requireNonNull(value);
		if (!value.referencesGroupHolder(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (postsByGroupHolder.stream().noneMatch(item -> sameRow(item, value, Post::getId))) postsByGroupHolder.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkPostsByGroupHolder(Post value) {
		Objects.requireNonNull(value);
		if (value.referencesGroupHolder(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (postsByGroupHolder.stream().anyMatch(item -> sameRow(item, value, Post::getId) && item.referencesGroupHolder(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		postsByGroupHolder.removeIf(item -> sameRow(item, value, Post::getId));
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
	public static GroupMember create(
		GroupRole role,
		Instant joinedAt,
		@Nullable Instant modAppointedAt,
		User user,
		Group group) {
		GroupMember m = new GroupMember();
		m.role = Objects.requireNonNull(role, "Trường role không được trống");
		m.joinedAt = Objects.requireNonNull(joinedAt, "Trường joinedAt không được trống");
		m.modAppointedAt = modAppointedAt;
		m.leftAt = null;
		m.user = Objects.requireNonNull(user, "Quan hệ user không được trống");
		m.group = Objects.requireNonNull(group, "Quan hệ group không được trống");
		return m;
	}

	public void appointModerator(Instant now) {
		if (this.role != GroupRole.MEMBER || this.leftAt != null) {
			throw new IllegalStateException("Chỉ thành viên hiện tại mới có thể bổ nhiệm");
		}
		this.role = GroupRole.GROUP_MOD;
		this.modAppointedAt = Objects.requireNonNull(now);
	}

	public void demoteModerator() {
		if (this.role != GroupRole.GROUP_MOD || this.leftAt != null) {
			throw new IllegalStateException("Chỉ quản trị viên nhóm hiện tại mới có thể giáng cấp");
		}
		this.role = GroupRole.MEMBER;
		this.modAppointedAt = null;
	}

	public void depart(Instant now) {
		if (this.leftAt != null) {
			throw new IllegalStateException("Thành viên đã rời nhóm");
		}
		this.leftAt = Objects.requireNonNull(now);
	}

	public void demoteOwnerToMember(){if(role!=GroupRole.OWNER)throw new IllegalStateException("Thành viên không phải chủ nhóm");role=GroupRole.MEMBER;modAppointedAt=null;}
	public void promoteToOwner(){if(role==GroupRole.OWNER)throw new IllegalStateException("Đã là chủ nhóm");role=GroupRole.OWNER;modAppointedAt=null;}

}
