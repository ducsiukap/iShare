package vn.ishare.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.GradeLevel;

/**
 * Relationship changes use the owning-side helpers; inverse collections are
 * read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case
 * transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "profiles")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Profile {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "avatar", nullable = true, columnDefinition = "text")
	private @Nullable String avatar;

	@Column(name = "bio", nullable = true, columnDefinition = "text")
	private @Nullable String bio;

	@Enumerated(EnumType.STRING)
	@Column(name = "grade_level", nullable = true, length = 30)
	private @Nullable GradeLevel gradeLevel;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, unique = true)
	private @Nullable User user;

	public Profile(
			@Nullable String avatar,
			@Nullable String bio,
			@Nullable GradeLevel gradeLevel,
			User user) {
		validateUser(user);
		this.avatar = avatar;
		this.bio = bio;
		this.gradeLevel = gradeLevel;
		changeUser(user);
	}

	/** Text mutation does not accept or alter an avatar/storage identity. */
	public void updateText(@Nullable String bio, @Nullable GradeLevel gradeLevel) {
		this.bio = bio;
		this.gradeLevel = gradeLevel;
	}

	private void validateUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ user không được trống");
		if (value != null && value.getProfile() != null && !sameRow(value.getProfile(), this, Profile::getId))
			throw new IllegalStateException("Quan hệ profile đã có đối tượng khác");
		if (user != null)
			user.getProfile();
	}

	public boolean referencesUser(@Nullable User value) {
		return sameRow(user, value, User::getId);
	}

	public void changeUser(@Nullable User value) {
		validateUser(value);
		if (sameRow(user, value, User::getId)) {
			if (value != null)
				value.linkProfile(this);
			return;
		}
		User previous = user;
		user = value;
		if (previous != null)
			previous.unlinkProfile(this);
		if (value != null)
			value.linkProfile(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
			Function<T, @Nullable Long> identifier) {
		if (first == second)
			return true;
		if (first == null || second == null)
			return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
 @Column(name="avatar_asset_id") private @Nullable Long avatarAssetId;
 @Column(name="legacy_avatar_url",columnDefinition="text") private @Nullable String legacyAvatarUrl;
 public void replaceAvatar(String url,long assetId){if(avatarAssetId==null && avatar!=null && legacyAvatarUrl==null) legacyAvatarUrl=avatar;avatar=url;avatarAssetId=assetId;}

}
