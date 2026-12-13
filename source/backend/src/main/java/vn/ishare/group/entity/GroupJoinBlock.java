package vn.ishare.group.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(
	name = "group_join_blocks",
	indexes = {
		@Index(name = "ux_group_join_blocks_pair", columnList = "group_id, blocked_user_id", unique = true)
	}
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GroupJoinBlock {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "blocked_user_id", nullable = false)
	private @Nullable User blockedUser;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "group_id", nullable = false)
	private @Nullable Group group;

	public GroupJoinBlock(
		User blockedUser,
		Group group) {
		validateBlockedUser(blockedUser);
		validateGroup(group);
		changeBlockedUser(blockedUser);
		changeGroup(group);
	}

	private void validateBlockedUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ blockedUser không được trống");
		if (value != null) value.getGroupJoinBlocksByBlockedUser().size();
		if (blockedUser != null) blockedUser.getGroupJoinBlocksByBlockedUser().size();
	}

	public boolean referencesBlockedUser(@Nullable User value) {
		return sameRow(blockedUser, value, User::getId);
	}

	public void changeBlockedUser(@Nullable User value) {
		validateBlockedUser(value);
		if (sameRow(blockedUser, value, User::getId)) {
			if (value != null) value.linkGroupJoinBlocksByBlockedUser(this);
			return;
		}
		User previous = blockedUser;
		blockedUser = value;
		if (previous != null) previous.unlinkGroupJoinBlocksByBlockedUser(this);
		if (value != null) value.linkGroupJoinBlocksByBlockedUser(this);
	}

	private void validateGroup(@Nullable Group value) {
		Objects.requireNonNull(value, "Quan hệ group không được trống");
		if (value != null) value.getJoinBlocks().size();
		if (group != null) group.getJoinBlocks().size();
	}

	public boolean referencesGroup(@Nullable Group value) {
		return sameRow(group, value, Group::getId);
	}

	public void changeGroup(@Nullable Group value) {
		validateGroup(value);
		if (sameRow(group, value, Group::getId)) {
			if (value != null) value.linkJoinBlocks(this);
			return;
		}
		Group previous = group;
		group = value;
		if (previous != null) previous.unlinkJoinBlocks(this);
		if (value != null) value.linkJoinBlocks(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}

	public static GroupJoinBlock create(User blockedUser, Group group) {
		GroupJoinBlock b = new GroupJoinBlock();
		b.blockedUser = Objects.requireNonNull(blockedUser, "Quan hệ blockedUser không được trống");
		b.group = Objects.requireNonNull(group, "Quan hệ group không được trống");
		return b;
	}
}
