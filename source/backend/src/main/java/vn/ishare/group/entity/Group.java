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
import vn.ishare.administration.entity.ReportCase;
import vn.ishare.group.entity.GroupJoinBlock;
import vn.ishare.group.entity.GroupJoinRequest;
import vn.ishare.group.entity.GroupMember;
import vn.ishare.group.enums.GroupModState;
import vn.ishare.group.enums.GroupPrivacy;
import vn.ishare.notification.entity.Notification;
import vn.ishare.post.entity.Post;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(
	name = "groups",
	indexes = {
		@Index(name = "ix_groups_creator_created_at", columnList = "creator_id, created_at"),
		@Index(name = "ix_groups_privacy_created_id", columnList = "privacy, created_at DESC, id DESC")
	}
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Group {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "name", nullable = false, length = 100)
	private String name;

	@Column(name = "description", nullable = true, length = 500)
	private @Nullable String description;

	@Enumerated(EnumType.STRING)
	@Column(name = "privacy", nullable = false, length = 30)
	private GroupPrivacy privacy;

	@Column(name = "join_question", nullable = true, columnDefinition = "text")
	private @Nullable String joinQuestion;

	@Column(name = "is_pre_approval_on", nullable = false)
	private boolean isPreApprovalOn;

	@Column(name = "is_anonymous_on", nullable = false)
	private boolean isAnonymousOn;

	@Column(name = "created_at", nullable = false, columnDefinition = "timestamptz")
	private Instant createdAt;

	@Column(name = "is_deleted", nullable = false)
	private boolean isDeleted;

	@Enumerated(EnumType.STRING)
	@Column(name = "mod_state", nullable = false, length = 30)
	private GroupModState modState;

	@Column(name = "invite_link", nullable = false, unique = true, columnDefinition = "text")
	private String inviteLink;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "creator_id", nullable = false)
	private @Nullable User creator;

	@OneToMany(mappedBy = "group", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Post> posts = new ArrayList<>();

	@OneToMany(mappedBy = "group", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Notification> notificationsByGroup = new ArrayList<>();

	@OneToMany(mappedBy = "group", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<ReportCase> reportCasesByGroup = new ArrayList<>();

	@OneToMany(mappedBy = "group", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<GroupMember> members = new ArrayList<>();

	@OneToMany(mappedBy = "group", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<GroupJoinBlock> joinBlocks = new ArrayList<>();

	@OneToMany(mappedBy = "group", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<GroupJoinRequest> joinRequests = new ArrayList<>();

	public Group(
		String name,
		@Nullable String description,
		GroupPrivacy privacy,
		@Nullable String joinQuestion,
		boolean isPreApprovalOn,
		boolean isAnonymousOn,
		Instant createdAt,
		boolean isDeleted,
		GroupModState modState,
		String inviteLink,
		User creator) {
		Objects.requireNonNull(name, "Trường name không được trống");
		Objects.requireNonNull(privacy, "Trường privacy không được trống");
		Objects.requireNonNull(createdAt, "Trường createdAt không được trống");
		Objects.requireNonNull(modState, "Trường modState không được trống");
		Objects.requireNonNull(inviteLink, "Trường inviteLink không được trống");
		validateCreator(creator);
		this.name = name;
		this.description = description;
		this.privacy = privacy;
		this.joinQuestion = joinQuestion;
		this.isPreApprovalOn = isPreApprovalOn;
		this.isAnonymousOn = isAnonymousOn;
		this.createdAt = createdAt;
		this.isDeleted = isDeleted;
		this.modState = modState;
		this.inviteLink = inviteLink;
		changeCreator(creator);
	}

	private void validateCreator(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ creator không được trống");
		if (value != null) value.getGroupsByCreator().size();
		if (creator != null) creator.getGroupsByCreator().size();
	}

	public boolean referencesCreator(@Nullable User value) {
		return sameRow(creator, value, User::getId);
	}

	public void changeCreator(@Nullable User value) {
		validateCreator(value);
		if (sameRow(creator, value, User::getId)) {
			if (value != null) value.linkGroupsByCreator(this);
			return;
		}
		User previous = creator;
		creator = value;
		if (previous != null) previous.unlinkGroupsByCreator(this);
		if (value != null) value.linkGroupsByCreator(this);
	}

	public List<Post> getPosts() {
		return Collections.unmodifiableList(posts);
	}

	public void addToPosts(Post value) {
		Objects.requireNonNull(value).changeGroup(this);
	}

	public void removeFromPosts(Post value) {
		Objects.requireNonNull(value);
		if (value.referencesGroup(this)) value.changeGroup(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkPosts(Post value) {
		Objects.requireNonNull(value);
		if (!value.referencesGroup(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (posts.stream().noneMatch(item -> sameRow(item, value, Post::getId))) posts.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkPosts(Post value) {
		Objects.requireNonNull(value);
		if (value.referencesGroup(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (posts.stream().anyMatch(item -> sameRow(item, value, Post::getId) && item.referencesGroup(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		posts.removeIf(item -> sameRow(item, value, Post::getId));
	}

	public List<Notification> getNotificationsByGroup() {
		return Collections.unmodifiableList(notificationsByGroup);
	}

	public void addToNotificationsByGroup(Notification value) {
		Objects.requireNonNull(value).changeGroup(this);
	}

	public void removeFromNotificationsByGroup(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesGroup(this)) value.changeGroup(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkNotificationsByGroup(Notification value) {
		Objects.requireNonNull(value);
		if (!value.referencesGroup(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationsByGroup.stream().noneMatch(item -> sameRow(item, value, Notification::getId))) notificationsByGroup.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkNotificationsByGroup(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesGroup(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationsByGroup.stream().anyMatch(item -> sameRow(item, value, Notification::getId) && item.referencesGroup(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		notificationsByGroup.removeIf(item -> sameRow(item, value, Notification::getId));
	}

	public List<ReportCase> getReportCasesByGroup() {
		return Collections.unmodifiableList(reportCasesByGroup);
	}

	public void addToReportCasesByGroup(ReportCase value) {
		Objects.requireNonNull(value).changeGroup(this);
	}

	public void removeFromReportCasesByGroup(ReportCase value) {
		Objects.requireNonNull(value);
		if (value.referencesGroup(this)) value.changeGroup(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkReportCasesByGroup(ReportCase value) {
		Objects.requireNonNull(value);
		if (!value.referencesGroup(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (reportCasesByGroup.stream().noneMatch(item -> sameRow(item, value, ReportCase::getId))) reportCasesByGroup.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkReportCasesByGroup(ReportCase value) {
		Objects.requireNonNull(value);
		if (value.referencesGroup(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (reportCasesByGroup.stream().anyMatch(item -> sameRow(item, value, ReportCase::getId) && item.referencesGroup(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		reportCasesByGroup.removeIf(item -> sameRow(item, value, ReportCase::getId));
	}

	public List<GroupMember> getMembers() {
		return Collections.unmodifiableList(members);
	}

	public void addToMembers(GroupMember value) {
		Objects.requireNonNull(value).changeGroup(this);
	}

	public void removeFromMembers(GroupMember value) {
		Objects.requireNonNull(value);
		if (value.referencesGroup(this)) value.changeGroup(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkMembers(GroupMember value) {
		Objects.requireNonNull(value);
		if (!value.referencesGroup(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (members.stream().noneMatch(item -> sameRow(item, value, GroupMember::getId))) members.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkMembers(GroupMember value) {
		Objects.requireNonNull(value);
		if (value.referencesGroup(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (members.stream().anyMatch(item -> sameRow(item, value, GroupMember::getId) && item.referencesGroup(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		members.removeIf(item -> sameRow(item, value, GroupMember::getId));
	}

	public List<GroupJoinBlock> getJoinBlocks() {
		return Collections.unmodifiableList(joinBlocks);
	}

	public void addToJoinBlocks(GroupJoinBlock value) {
		Objects.requireNonNull(value).changeGroup(this);
	}

	public void removeFromJoinBlocks(GroupJoinBlock value) {
		Objects.requireNonNull(value);
		if (value.referencesGroup(this)) value.changeGroup(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkJoinBlocks(GroupJoinBlock value) {
		Objects.requireNonNull(value);
		if (!value.referencesGroup(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (joinBlocks.stream().noneMatch(item -> sameRow(item, value, GroupJoinBlock::getId))) joinBlocks.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkJoinBlocks(GroupJoinBlock value) {
		Objects.requireNonNull(value);
		if (value.referencesGroup(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (joinBlocks.stream().anyMatch(item -> sameRow(item, value, GroupJoinBlock::getId) && item.referencesGroup(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		joinBlocks.removeIf(item -> sameRow(item, value, GroupJoinBlock::getId));
	}

	public List<GroupJoinRequest> getJoinRequests() {
		return Collections.unmodifiableList(joinRequests);
	}

	public void addToJoinRequests(GroupJoinRequest value) {
		Objects.requireNonNull(value).changeGroup(this);
	}

	public void removeFromJoinRequests(GroupJoinRequest value) {
		Objects.requireNonNull(value);
		if (value.referencesGroup(this)) value.changeGroup(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkJoinRequests(GroupJoinRequest value) {
		Objects.requireNonNull(value);
		if (!value.referencesGroup(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (joinRequests.stream().noneMatch(item -> sameRow(item, value, GroupJoinRequest::getId))) joinRequests.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkJoinRequests(GroupJoinRequest value) {
		Objects.requireNonNull(value);
		if (value.referencesGroup(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (joinRequests.stream().anyMatch(item -> sameRow(item, value, GroupJoinRequest::getId) && item.referencesGroup(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		joinRequests.removeIf(item -> sameRow(item, value, GroupJoinRequest::getId));
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
	public static Group create(
		String name,
		@Nullable String description,
		GroupPrivacy privacy,
		@Nullable String joinQuestion,
		boolean isPreApprovalOn,
		boolean isAnonymousOn,
		Instant createdAt,
		boolean isDeleted,
		GroupModState modState,
		String inviteLink,
		User creator) {
		Group g = new Group();
		g.name = Objects.requireNonNull(name, "Trường name không được trống");
		g.description = description;
		g.privacy = Objects.requireNonNull(privacy, "Trường privacy không được trống");
		g.joinQuestion = joinQuestion;
		g.isPreApprovalOn = isPreApprovalOn;
		g.isAnonymousOn = isAnonymousOn;
		g.createdAt = Objects.requireNonNull(createdAt, "Trường createdAt không được trống");
		g.isDeleted = isDeleted;
		g.modState = Objects.requireNonNull(modState, "Trường modState không được trống");
		g.inviteLink = Objects.requireNonNull(inviteLink, "Trường inviteLink không được trống");
		g.creator = Objects.requireNonNull(creator, "Quan hệ creator không được trống");
		return g;
	}

	public void updateSettings(
		String name,
		@Nullable String description,
		GroupPrivacy privacy,
		boolean isPreApprovalOn,
		boolean isAnonymousOn,
		@Nullable String joinQuestion) {
		this.name = Objects.requireNonNull(name, "Trường name không được trống");
		this.description = description;
		this.privacy = Objects.requireNonNull(privacy, "Trường privacy không được trống");
		this.isPreApprovalOn = isPreApprovalOn;
		this.isAnonymousOn = isAnonymousOn;
		this.joinQuestion = joinQuestion;
	}

	public boolean isInstantJoin() {
		return this.privacy == GroupPrivacy.PUBLIC
			&& (this.joinQuestion == null || this.joinQuestion.isBlank());
	}

	public void applyModeration(GroupModState targetState) {
		Objects.requireNonNull(targetState, "Trường modState không được trống");
		if (this.modState == GroupModState.HIDDEN && targetState != GroupModState.HIDDEN) {
			throw new IllegalStateException("Nhóm đã bị ẩn vĩnh viễn");
		}
		this.modState = targetState;
	}

	public void softDelete(){isDeleted=true;}

}
