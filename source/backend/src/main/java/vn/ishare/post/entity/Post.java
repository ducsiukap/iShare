package vn.ishare.post.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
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
import org.hibernate.annotations.Array;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.Nullable;
import vn.ishare.administration.entity.Appeal;
import vn.ishare.administration.entity.ReportCase;
import vn.ishare.administration.entity.Warning;
import vn.ishare.ai.entity.AiDecisionLog;
import vn.ishare.ai.entity.PostSummary;
import vn.ishare.discovery.entity.PostTrendingStat;
import vn.ishare.group.entity.Group;
import vn.ishare.group.entity.GroupMember;
import vn.ishare.interaction.entity.Bookmark;
import vn.ishare.notification.entity.MutedPost;
import vn.ishare.notification.entity.Notification;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Mention;
import vn.ishare.post.entity.Poll;
import vn.ishare.post.entity.PostAttachment;
import vn.ishare.post.entity.PostRevision;
import vn.ishare.post.entity.Upvote;
import vn.ishare.post.enums.LockLevel;
import vn.ishare.post.enums.LockedBy;
import vn.ishare.post.enums.ModState;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.enums.ViolationCategory;
import vn.ishare.topic.entity.PostTag;
import vn.ishare.topic.entity.PostTopic;
import vn.ishare.topic.entity.TopicSuggestion;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.GradeLevel;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "posts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Post {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "title", nullable = true, length = 150)
	private @Nullable String title;

	@Column(name = "content", nullable = true, columnDefinition = "text")
	private @Nullable String content;

	@Enumerated(EnumType.STRING)
	@Column(name = "grade_level", nullable = true, length = 30)
	private @Nullable GradeLevel gradeLevel;

	@Column(name = "created_at", nullable = false, columnDefinition = "timestamptz")
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false, columnDefinition = "timestamptz")
	private Instant updatedAt;

	@Enumerated(EnumType.STRING)
	@Column(name = "publish_state", nullable = false, length = 30)
	private PublishState publishState;

	@Enumerated(EnumType.STRING)
	@Column(name = "mod_state", nullable = false, length = 30)
	private ModState modState;

	@Enumerated(EnumType.STRING)
	@Column(name = "lock_level", nullable = false, length = 30)
	private LockLevel lockLevel;

	@Enumerated(EnumType.STRING)
	@Column(name = "locked_by", nullable = true, length = 30)
	private @Nullable LockedBy lockedBy;

	@Column(name = "published_at", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant publishedAt;

	@Column(name = "rejection_reason", nullable = true, columnDefinition = "text")
	private @Nullable String rejectionReason;

	@Enumerated(EnumType.STRING)
	@Column(name = "violation_category", nullable = true, length = 30)
	private @Nullable ViolationCategory violationCategory;

	@Column(name = "is_in_review_queue", nullable = false)
	private boolean isInReviewQueue;

	@Column(name = "is_edited_while_hidden", nullable = false)
	private boolean isEditedWhileHidden;

	@Column(name = "deleted_at", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant deletedAt;

	@Enumerated(EnumType.STRING)
	@Column(name = "publish_state_before_delete", nullable = true, length = 30)
	private @Nullable PublishState publishStateBeforeDelete;

	@Column(name = "is_permanently_deleted", nullable = false)
	private boolean isPermanentlyDeleted;

	@Column(name = "rejected_at", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant rejectedAt;

	@Column(name = "is_anonymous", nullable = false)
	private boolean isAnonymous;

	@Column(name = "scan_score", nullable = true)
	private @Nullable Double scanScore;

	@Column(name = "is_awaiting_group_review", nullable = false)
	private boolean isAwaitingGroupReview;

	@Column(name = "last_holder_action_at", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant lastHolderActionAt;

	@Column(name = "is_removed_from_group", nullable = false)
	private boolean isRemovedFromGroup;

	@Column(name = "is_points_deducted", nullable = false)
	private boolean isPointsDeducted;

	@Column(name = "deducted_points", nullable = true)
	private @Nullable Integer deductedPoints;

	@JdbcTypeCode(SqlTypes.VECTOR)
	@Array(length = 1536)
	@Column(name = "embedding", nullable = true, columnDefinition = "vector(1536)")
	private float @Nullable [] embedding;

	@Column(name = "needs_embedding", nullable = false)
	private boolean needsEmbedding;

	@Column(name = "text_version", nullable = false)
	private long textVersion = 1L;

	@Column(name = "scan_version", nullable = false)
	private long scanVersion = 1L;

	@Column(name = "embedding_text_version", nullable = true)
	private @Nullable Long embeddingTextVersion;

	@Column(name = "group_review_version", nullable = false)
	private long groupReviewVersion = 1L;

	@Column(name = "group_hold_version", nullable = false)
	private long groupHoldVersion = 1L;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "author_id", nullable = false)
	private @Nullable User author;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "group_id", nullable = true)
	private @Nullable Group group;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "group_holder_id", nullable = true)
	private @Nullable GroupMember groupHolder;

	@OneToMany(mappedBy = "post", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Mention> mentions = new ArrayList<>();

	@OneToMany(mappedBy = "post", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Bookmark> bookmarksByPost = new ArrayList<>();

	@OneToMany(mappedBy = "post", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<PostAttachment> attachments = new ArrayList<>();

	@OneToOne(mappedBy = "post", fetch = FetchType.LAZY)
	private @Nullable Poll poll;

	@OneToMany(mappedBy = "post", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<PostRevision> revisions = new ArrayList<>();

	@OneToMany(mappedBy = "post", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Comment> comments = new ArrayList<>();

	@OneToMany(mappedBy = "post", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<PostTopic> postTopics = new ArrayList<>();

	@OneToMany(mappedBy = "post", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<PostTag> postTags = new ArrayList<>();

	@OneToMany(mappedBy = "post", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<TopicSuggestion> topicSuggestionsByPost = new ArrayList<>();

	@OneToMany(mappedBy = "post", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Notification> notificationsByPost = new ArrayList<>();

	@OneToMany(mappedBy = "post", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<MutedPost> mutedPostsByPost = new ArrayList<>();

	@OneToMany(mappedBy = "post", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<ReportCase> reportCasesByPost = new ArrayList<>();

	@OneToMany(mappedBy = "post", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Warning> warningsByPost = new ArrayList<>();

	@OneToMany(mappedBy = "post", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Appeal> appealsByPost = new ArrayList<>();

	@OneToMany(mappedBy = "post", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Upvote> upvotes = new ArrayList<>();

	@OneToMany(mappedBy = "post", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<AiDecisionLog> aiDecisionLogsByPost = new ArrayList<>();

	@OneToOne(mappedBy = "post", fetch = FetchType.LAZY)
	private @Nullable PostSummary summary;

	@OneToOne(mappedBy = "post", fetch = FetchType.LAZY)
	private @Nullable PostTrendingStat postTrendingStatByPost;

	public Post(
		@Nullable String title,
		@Nullable String content,
		@Nullable GradeLevel gradeLevel,
		Instant createdAt,
		Instant updatedAt,
		PublishState publishState,
		ModState modState,
		LockLevel lockLevel,
		@Nullable LockedBy lockedBy,
		@Nullable Instant publishedAt,
		@Nullable String rejectionReason,
		@Nullable ViolationCategory violationCategory,
		boolean isInReviewQueue,
		boolean isEditedWhileHidden,
		@Nullable Instant deletedAt,
		@Nullable PublishState publishStateBeforeDelete,
		boolean isPermanentlyDeleted,
		@Nullable Instant rejectedAt,
		boolean isAnonymous,
		@Nullable Double scanScore,
		boolean isAwaitingGroupReview,
		@Nullable Instant lastHolderActionAt,
		boolean isRemovedFromGroup,
		boolean isPointsDeducted,
		@Nullable Integer deductedPoints,
		float @Nullable [] embedding,
		boolean needsEmbedding,
		User author,
		@Nullable Group group,
		@Nullable GroupMember groupHolder) {
		Objects.requireNonNull(createdAt, "Trường createdAt không được trống");
		Objects.requireNonNull(updatedAt, "Trường updatedAt không được trống");
		Objects.requireNonNull(publishState, "Trường publishState không được trống");
		Objects.requireNonNull(modState, "Trường modState không được trống");
		Objects.requireNonNull(lockLevel, "Trường lockLevel không được trống");
		validateAuthor(author);
		validateGroup(group);
		validateGroupHolder(groupHolder);
		this.title = title;
		this.content = content;
		this.gradeLevel = gradeLevel;
		this.createdAt = createdAt;
		this.updatedAt = updatedAt;
		this.publishState = publishState;
		this.modState = modState;
		this.lockLevel = lockLevel;
		this.lockedBy = lockedBy;
		this.publishedAt = publishedAt;
		this.rejectionReason = rejectionReason;
		this.violationCategory = violationCategory;
		this.isInReviewQueue = isInReviewQueue;
		this.isEditedWhileHidden = isEditedWhileHidden;
		this.deletedAt = deletedAt;
		this.publishStateBeforeDelete = publishStateBeforeDelete;
		this.isPermanentlyDeleted = isPermanentlyDeleted;
		this.rejectedAt = rejectedAt;
		this.isAnonymous = isAnonymous;
		this.scanScore = scanScore;
		this.isAwaitingGroupReview = isAwaitingGroupReview;
		this.lastHolderActionAt = lastHolderActionAt;
		this.isRemovedFromGroup = isRemovedFromGroup;
		this.isPointsDeducted = isPointsDeducted;
		this.deductedPoints = deductedPoints;
		this.embedding = embedding;
		this.needsEmbedding = needsEmbedding;
		changeAuthor(author);
		changeGroup(group);
		changeGroupHolder(groupHolder);
	}

	private void validateAuthor(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ author không được trống");
		if (value != null) value.getPostsByAuthor().size();
		if (author != null) author.getPostsByAuthor().size();
	}

	public boolean referencesAuthor(@Nullable User value) {
		return sameRow(author, value, User::getId);
	}

	public void changeAuthor(@Nullable User value) {
		validateAuthor(value);
		if (sameRow(author, value, User::getId)) {
			if (value != null) value.linkPostsByAuthor(this);
			return;
		}
		User previous = author;
		author = value;
		if (previous != null) previous.unlinkPostsByAuthor(this);
		if (value != null) value.linkPostsByAuthor(this);
	}

	private void validateGroup(@Nullable Group value) {
		if (value != null) value.getPosts().size();
		if (group != null) group.getPosts().size();
	}

	public boolean referencesGroup(@Nullable Group value) {
		return sameRow(group, value, Group::getId);
	}

	public void changeGroup(@Nullable Group value) {
		validateGroup(value);
		if (sameRow(group, value, Group::getId)) {
			if (value != null) value.linkPosts(this);
			return;
		}
		Group previous = group;
		group = value;
		if (previous != null) previous.unlinkPosts(this);
		if (value != null) value.linkPosts(this);
	}

	private void validateGroupHolder(@Nullable GroupMember value) {
		if (value != null) value.getPostsByGroupHolder().size();
		if (groupHolder != null) groupHolder.getPostsByGroupHolder().size();
	}

	public boolean referencesGroupHolder(@Nullable GroupMember value) {
		return sameRow(groupHolder, value, GroupMember::getId);
	}

	public void changeGroupHolder(@Nullable GroupMember value) {
		validateGroupHolder(value);
		if (sameRow(groupHolder, value, GroupMember::getId)) {
			if (value != null) value.linkPostsByGroupHolder(this);
			return;
		}
		GroupMember previous = groupHolder;
		groupHolder = value;
		if (previous != null) previous.unlinkPostsByGroupHolder(this);
		if (value != null) value.linkPostsByGroupHolder(this);
	}

	public List<Mention> getMentions() {
		return Collections.unmodifiableList(mentions);
	}

	public void addToMentions(Mention value) {
		Objects.requireNonNull(value).changePost(this);
	}

	public void removeFromMentions(Mention value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) value.changePost(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkMentions(Mention value) {
		Objects.requireNonNull(value);
		if (!value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (mentions.stream().noneMatch(item -> sameRow(item, value, Mention::getId))) mentions.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkMentions(Mention value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (mentions.stream().anyMatch(item -> sameRow(item, value, Mention::getId) && item.referencesPost(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		mentions.removeIf(item -> sameRow(item, value, Mention::getId));
	}

	public List<Bookmark> getBookmarksByPost() {
		return Collections.unmodifiableList(bookmarksByPost);
	}

	public void addToBookmarksByPost(Bookmark value) {
		Objects.requireNonNull(value).changePost(this);
	}

	public void removeFromBookmarksByPost(Bookmark value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) value.changePost(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkBookmarksByPost(Bookmark value) {
		Objects.requireNonNull(value);
		if (!value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (bookmarksByPost.stream().noneMatch(item -> sameRow(item, value, Bookmark::getId))) bookmarksByPost.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkBookmarksByPost(Bookmark value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (bookmarksByPost.stream().anyMatch(item -> sameRow(item, value, Bookmark::getId) && item.referencesPost(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		bookmarksByPost.removeIf(item -> sameRow(item, value, Bookmark::getId));
	}

	public List<PostAttachment> getAttachments() {
		return Collections.unmodifiableList(attachments);
	}

	public void addToAttachments(PostAttachment value) {
		Objects.requireNonNull(value).changePost(this);
	}

	public void removeFromAttachments(PostAttachment value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) value.changePost(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkAttachments(PostAttachment value) {
		Objects.requireNonNull(value);
		if (!value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (attachments.stream().noneMatch(item -> sameRow(item, value, PostAttachment::getId))) attachments.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkAttachments(PostAttachment value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (attachments.stream().anyMatch(item -> sameRow(item, value, PostAttachment::getId) && item.referencesPost(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		attachments.removeIf(item -> sameRow(item, value, PostAttachment::getId));
	}

	public void changePoll(@Nullable Poll value) {
		if (value != null) {
			value.changePost(this);
		} else if (poll != null) {
			poll.changePost(null);
		}
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkPoll(Poll value) {
		Objects.requireNonNull(value);
		if (!value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (poll != null && !sameRow(poll, value, Poll::getId))
			throw new IllegalStateException("Quan hệ poll đã có đối tượng khác");
		poll = value;
	}

	/** Clears an inverse reference only after its owner has moved or detached. */
	public void unlinkPoll(Poll value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (poll != null && sameRow(poll, value, Poll::getId) && poll.referencesPost(this))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		if (sameRow(poll, value, Poll::getId)) poll = null;
	}

	public List<PostRevision> getRevisions() {
		return Collections.unmodifiableList(revisions);
	}

	public void addToRevisions(PostRevision value) {
		Objects.requireNonNull(value).changePost(this);
	}

	public void removeFromRevisions(PostRevision value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) value.changePost(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkRevisions(PostRevision value) {
		Objects.requireNonNull(value);
		if (!value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (revisions.stream().noneMatch(item -> sameRow(item, value, PostRevision::getId))) revisions.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkRevisions(PostRevision value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (revisions.stream().anyMatch(item -> sameRow(item, value, PostRevision::getId) && item.referencesPost(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		revisions.removeIf(item -> sameRow(item, value, PostRevision::getId));
	}

	public List<Comment> getComments() {
		return Collections.unmodifiableList(comments);
	}

	public void addToComments(Comment value) {
		Objects.requireNonNull(value).changePost(this);
	}

	public void removeFromComments(Comment value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) value.changePost(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkComments(Comment value) {
		Objects.requireNonNull(value);
		if (!value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (comments.stream().noneMatch(item -> sameRow(item, value, Comment::getId))) comments.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkComments(Comment value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (comments.stream().anyMatch(item -> sameRow(item, value, Comment::getId) && item.referencesPost(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		comments.removeIf(item -> sameRow(item, value, Comment::getId));
	}

	public List<PostTopic> getPostTopics() {
		return Collections.unmodifiableList(postTopics);
	}

	public void addToPostTopics(PostTopic value) {
		Objects.requireNonNull(value).changePost(this);
	}

	public void removeFromPostTopics(PostTopic value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) value.changePost(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkPostTopics(PostTopic value) {
		Objects.requireNonNull(value);
		if (!value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (postTopics.stream().noneMatch(item -> sameRow(item, value, PostTopic::getId))) postTopics.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkPostTopics(PostTopic value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (postTopics.stream().anyMatch(item -> sameRow(item, value, PostTopic::getId) && item.referencesPost(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		postTopics.removeIf(item -> sameRow(item, value, PostTopic::getId));
	}

	public List<PostTag> getPostTags() {
		return Collections.unmodifiableList(postTags);
	}

	public void addToPostTags(PostTag value) {
		Objects.requireNonNull(value).changePost(this);
	}

	public void removeFromPostTags(PostTag value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) value.changePost(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkPostTags(PostTag value) {
		Objects.requireNonNull(value);
		if (!value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (postTags.stream().noneMatch(item -> sameRow(item, value, PostTag::getId))) postTags.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkPostTags(PostTag value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (postTags.stream().anyMatch(item -> sameRow(item, value, PostTag::getId) && item.referencesPost(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		postTags.removeIf(item -> sameRow(item, value, PostTag::getId));
	}

	public List<TopicSuggestion> getTopicSuggestionsByPost() {
		return Collections.unmodifiableList(topicSuggestionsByPost);
	}

	public void addToTopicSuggestionsByPost(TopicSuggestion value) {
		Objects.requireNonNull(value).changePost(this);
	}

	public void removeFromTopicSuggestionsByPost(TopicSuggestion value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) value.changePost(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkTopicSuggestionsByPost(TopicSuggestion value) {
		Objects.requireNonNull(value);
		if (!value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (topicSuggestionsByPost.stream().noneMatch(item -> sameRow(item, value, TopicSuggestion::getId))) topicSuggestionsByPost.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkTopicSuggestionsByPost(TopicSuggestion value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (topicSuggestionsByPost.stream().anyMatch(item -> sameRow(item, value, TopicSuggestion::getId) && item.referencesPost(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		topicSuggestionsByPost.removeIf(item -> sameRow(item, value, TopicSuggestion::getId));
	}

	public List<Notification> getNotificationsByPost() {
		return Collections.unmodifiableList(notificationsByPost);
	}

	public void addToNotificationsByPost(Notification value) {
		Objects.requireNonNull(value).changePost(this);
	}

	public void removeFromNotificationsByPost(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) value.changePost(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkNotificationsByPost(Notification value) {
		Objects.requireNonNull(value);
		if (!value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationsByPost.stream().noneMatch(item -> sameRow(item, value, Notification::getId))) notificationsByPost.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkNotificationsByPost(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationsByPost.stream().anyMatch(item -> sameRow(item, value, Notification::getId) && item.referencesPost(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		notificationsByPost.removeIf(item -> sameRow(item, value, Notification::getId));
	}

	public List<MutedPost> getMutedPostsByPost() {
		return Collections.unmodifiableList(mutedPostsByPost);
	}

	public void addToMutedPostsByPost(MutedPost value) {
		Objects.requireNonNull(value).changePost(this);
	}

	public void removeFromMutedPostsByPost(MutedPost value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) value.changePost(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkMutedPostsByPost(MutedPost value) {
		Objects.requireNonNull(value);
		if (!value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (mutedPostsByPost.stream().noneMatch(item -> sameRow(item, value, MutedPost::getId))) mutedPostsByPost.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkMutedPostsByPost(MutedPost value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (mutedPostsByPost.stream().anyMatch(item -> sameRow(item, value, MutedPost::getId) && item.referencesPost(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		mutedPostsByPost.removeIf(item -> sameRow(item, value, MutedPost::getId));
	}

	public List<ReportCase> getReportCasesByPost() {
		return Collections.unmodifiableList(reportCasesByPost);
	}

	public void addToReportCasesByPost(ReportCase value) {
		Objects.requireNonNull(value).changePost(this);
	}

	public void removeFromReportCasesByPost(ReportCase value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) value.changePost(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkReportCasesByPost(ReportCase value) {
		Objects.requireNonNull(value);
		if (!value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (reportCasesByPost.stream().noneMatch(item -> sameRow(item, value, ReportCase::getId))) reportCasesByPost.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkReportCasesByPost(ReportCase value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (reportCasesByPost.stream().anyMatch(item -> sameRow(item, value, ReportCase::getId) && item.referencesPost(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		reportCasesByPost.removeIf(item -> sameRow(item, value, ReportCase::getId));
	}

	public List<Warning> getWarningsByPost() {
		return Collections.unmodifiableList(warningsByPost);
	}

	public void addToWarningsByPost(Warning value) {
		Objects.requireNonNull(value).changePost(this);
	}

	public void removeFromWarningsByPost(Warning value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) value.changePost(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkWarningsByPost(Warning value) {
		Objects.requireNonNull(value);
		if (!value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (warningsByPost.stream().noneMatch(item -> sameRow(item, value, Warning::getId))) warningsByPost.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkWarningsByPost(Warning value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (warningsByPost.stream().anyMatch(item -> sameRow(item, value, Warning::getId) && item.referencesPost(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		warningsByPost.removeIf(item -> sameRow(item, value, Warning::getId));
	}

	public List<Appeal> getAppealsByPost() {
		return Collections.unmodifiableList(appealsByPost);
	}

	public void addToAppealsByPost(Appeal value) {
		Objects.requireNonNull(value).changePost(this);
	}

	public void removeFromAppealsByPost(Appeal value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) value.changePost(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkAppealsByPost(Appeal value) {
		Objects.requireNonNull(value);
		if (!value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (appealsByPost.stream().noneMatch(item -> sameRow(item, value, Appeal::getId))) appealsByPost.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkAppealsByPost(Appeal value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (appealsByPost.stream().anyMatch(item -> sameRow(item, value, Appeal::getId) && item.referencesPost(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		appealsByPost.removeIf(item -> sameRow(item, value, Appeal::getId));
	}

	public List<Upvote> getUpvotes() {
		return Collections.unmodifiableList(upvotes);
	}

	public void addToUpvotes(Upvote value) {
		Objects.requireNonNull(value).changePost(this);
	}

	public void removeFromUpvotes(Upvote value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) value.changePost(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkUpvotes(Upvote value) {
		Objects.requireNonNull(value);
		if (!value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (upvotes.stream().noneMatch(item -> sameRow(item, value, Upvote::getId))) upvotes.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkUpvotes(Upvote value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (upvotes.stream().anyMatch(item -> sameRow(item, value, Upvote::getId) && item.referencesPost(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		upvotes.removeIf(item -> sameRow(item, value, Upvote::getId));
	}

	public List<AiDecisionLog> getAiDecisionLogsByPost() {
		return Collections.unmodifiableList(aiDecisionLogsByPost);
	}

	public void addToAiDecisionLogsByPost(AiDecisionLog value) {
		Objects.requireNonNull(value).changePost(this);
	}

	public void removeFromAiDecisionLogsByPost(AiDecisionLog value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) value.changePost(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkAiDecisionLogsByPost(AiDecisionLog value) {
		Objects.requireNonNull(value);
		if (!value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (aiDecisionLogsByPost.stream().noneMatch(item -> sameRow(item, value, AiDecisionLog::getId))) aiDecisionLogsByPost.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkAiDecisionLogsByPost(AiDecisionLog value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (aiDecisionLogsByPost.stream().anyMatch(item -> sameRow(item, value, AiDecisionLog::getId) && item.referencesPost(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		aiDecisionLogsByPost.removeIf(item -> sameRow(item, value, AiDecisionLog::getId));
	}

	public void changeSummary(@Nullable PostSummary value) {
		if (value != null) {
			value.changePost(this);
		} else if (summary != null) {
			summary.changePost(null);
		}
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkSummary(PostSummary value) {
		Objects.requireNonNull(value);
		if (!value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (summary != null && !sameRow(summary, value, PostSummary::getId))
			throw new IllegalStateException("Quan hệ summary đã có đối tượng khác");
		summary = value;
	}

	/** Clears an inverse reference only after its owner has moved or detached. */
	public void unlinkSummary(PostSummary value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (summary != null && sameRow(summary, value, PostSummary::getId) && summary.referencesPost(this))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		if (sameRow(summary, value, PostSummary::getId)) summary = null;
	}

	public void changePostTrendingStatByPost(@Nullable PostTrendingStat value) {
		if (value != null) {
			value.changePost(this);
		} else if (postTrendingStatByPost != null) {
			postTrendingStatByPost.changePost(null);
		}
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkPostTrendingStatByPost(PostTrendingStat value) {
		Objects.requireNonNull(value);
		if (!value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (postTrendingStatByPost != null && !sameRow(postTrendingStatByPost, value, PostTrendingStat::getId))
			throw new IllegalStateException("Quan hệ postTrendingStatByPost đã có đối tượng khác");
		postTrendingStatByPost = value;
	}

	/** Clears an inverse reference only after its owner has moved or detached. */
	public void unlinkPostTrendingStatByPost(PostTrendingStat value) {
		Objects.requireNonNull(value);
		if (value.referencesPost(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (postTrendingStatByPost != null && sameRow(postTrendingStatByPost, value, PostTrendingStat::getId) && postTrendingStatByPost.referencesPost(this))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		if (sameRow(postTrendingStatByPost, value, PostTrendingStat::getId)) postTrendingStatByPost = null;
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}

	/** Creates a draft without initializing inverse collections on hot parents. */
	public static Post createDraft(
		@Nullable String title,
		@Nullable String content,
		@Nullable GradeLevel gradeLevel,
		boolean isAnonymous,
		User author,
		@Nullable Group group,
		Instant now) {
		Objects.requireNonNull(author, "Quan hệ author không được trống");
		Objects.requireNonNull(now, "Trường now không được trống");
		Post post = new Post();
		post.title = title;
		post.content = content;
		post.gradeLevel = gradeLevel;
		post.createdAt = now;
		post.updatedAt = now;
		post.publishState = PublishState.DRAFT;
		post.modState = ModState.NORMAL;
		post.lockLevel = LockLevel.NONE;
		post.isAnonymous = isAnonymous;
		post.author = author;
		post.group = group;
		post.textVersion = 1L;
		post.scanVersion = 1L;
		post.groupReviewVersion = 1L;
		post.groupHoldVersion = 1L;
		return post;
	}

	public void updateDraft(
		@Nullable String title,
		@Nullable String content,
		@Nullable GradeLevel gradeLevel,
		boolean isAnonymous,
		Instant now) {
		this.title = title;
		this.content = content;
		this.gradeLevel = gradeLevel;
		this.isAnonymous = isAnonymous;
		this.updatedAt = now;
	}

	public void applySubmittedEdit(
		@Nullable String title,
		@Nullable String content,
		@Nullable GradeLevel gradeLevel,
		boolean textChanged,
		boolean scanInputChanged,
		Instant now) {
		this.title = title;
		this.content = content;
		this.gradeLevel = gradeLevel;
		this.updatedAt = now;
		if (textChanged) {
			this.textVersion++;
		}
		if (scanInputChanged) {
			this.scanVersion++;
		}
		if (this.publishState == PublishState.HIDDEN) {
			this.isEditedWhileHidden = true;
		}
	}

	public void bumpScanVersion() {
		this.scanVersion++;
	}

	public void bumpGroupReviewVersion() {
		this.groupReviewVersion++;
	}

	public void bumpGroupHoldVersion() {
		this.groupHoldVersion++;
	}

	public void touchGroupHold(Instant now) {
		this.lastHolderActionAt = Objects.requireNonNull(now);
	}

	public void claimGroupReview(GroupMember holder, Instant now) {
		this.groupHolder = Objects.requireNonNull(holder);
		this.lastHolderActionAt = Objects.requireNonNull(now);
		this.groupHoldVersion++;
	}

	public void releaseGroupHold() {
		if (this.groupHolder != null || this.lastHolderActionAt != null) {
			this.groupHolder = null;
			this.lastHolderActionAt = null;
			this.groupHoldVersion++;
		}
	}

	public void publishFromGroup(Instant now) {
		this.publishState = PublishState.PUBLISHED;
		if (this.publishedAt == null) {
			this.publishedAt = now;
		}
		this.isInReviewQueue = false;
		this.isAwaitingGroupReview = false;
		this.rejectionReason = null;
		this.violationCategory = null;
		this.rejectedAt = null;
		this.groupHolder = null;
		this.lastHolderActionAt = null;
		this.groupHoldVersion++;
		this.needsEmbedding = true;
		this.updatedAt = now;
	}

	public void rejectFromGroup(String reason, Instant now) {
		this.publishState = PublishState.REJECTED;
		this.isInReviewQueue = false;
		this.isAwaitingGroupReview = false;
		this.rejectionReason = Objects.requireNonNull(reason);
		this.violationCategory = null;
		this.rejectedAt = now;
		this.groupHolder = null;
		this.lastHolderActionAt = null;
		this.groupHoldVersion++;
		this.updatedAt = now;
	}

	public boolean removeFromGroup() {
		if (this.isRemovedFromGroup) {
			return false;
		}
		this.isRemovedFromGroup = true;
		return true;
	}

	public void markPendingScan(Instant now) {
		this.publishState = PublishState.PENDING;
		this.isInReviewQueue = false;
		this.isAwaitingGroupReview = false;
		this.rejectionReason = null;
		this.violationCategory = null;
		this.rejectedAt = null;
		this.updatedAt = now;
	}

	public void returnToDraftAfterBlockedSubmission(Instant now) {
		this.publishState = PublishState.DRAFT;
		this.isInReviewQueue = false;
		this.isAwaitingGroupReview = false;
		this.scanVersion++;
		this.updatedAt = now;
	}

	public void markAwaitingGroupReview(Instant now) {
		this.publishState = PublishState.PENDING;
		this.isInReviewQueue = false;
		this.isAwaitingGroupReview = true;
		this.groupReviewVersion++;
		this.updatedAt = now;
	}

	public void markPublished(Instant now) {
		this.publishState = PublishState.PUBLISHED;
		if (this.publishedAt == null) {
			this.publishedAt = now;
		}
		this.isInReviewQueue = false;
		this.isAwaitingGroupReview = false;
		this.rejectionReason = null;
		this.violationCategory = null;
		this.rejectedAt = null;
		this.needsEmbedding = true;
		this.updatedAt = now;
	}

	public void markSystemReviewQueue(Instant now) {
		this.publishState = PublishState.PENDING;
		this.isInReviewQueue = true;
		this.isAwaitingGroupReview = false;
		this.updatedAt = now;
	}

	public void markAiRejected(ViolationCategory category, String reason, Instant now) {
		this.publishState = PublishState.REJECTED;
		this.violationCategory = category;
		this.rejectionReason = reason;
		this.rejectedAt = now;
		this.isInReviewQueue = false;
		this.isAwaitingGroupReview = false;
		this.updatedAt = now;
	}

	public void selfHide(Instant now) {
		this.publishState = PublishState.HIDDEN;
		this.updatedAt = now;
	}

	public void unhide(Instant now) {
		this.publishState = PublishState.PUBLISHED;
		this.isEditedWhileHidden = false;
		this.updatedAt = now;
	}

	public void flagAfterRescan() {
		this.modState = ModState.FLAGGED;
		this.isInReviewQueue = true;
	}

	public void resolveAiFlag(boolean hide, Instant now) {
		this.modState = hide ? ModState.HIDDEN : ModState.NORMAL;
		this.isInReviewQueue = false;
		this.updatedAt = now;
	}

	public void setLock(LockLevel level, @Nullable LockedBy by, Instant now) {
		this.lockLevel = Objects.requireNonNull(level);
		this.lockedBy = level == LockLevel.NONE ? null : by;
		this.updatedAt = now;
	}

	public void softDelete(Instant now) {
		if (this.publishState != PublishState.DELETED) {
			this.publishStateBeforeDelete = this.publishState;
			this.deletedAt = now;
			this.publishState = PublishState.DELETED;
		}
		this.isInReviewQueue = false;
		this.isAwaitingGroupReview = false;
		this.groupHolder = null;
		this.lastHolderActionAt = null;
		this.updatedAt = now;
	}

	public void restoreBeforeDeadline(Instant now) {
		PublishState target = this.publishStateBeforeDelete == PublishState.PENDING
			? PublishState.DRAFT
			: Objects.requireNonNullElse(this.publishStateBeforeDelete, PublishState.DRAFT);
		this.publishState = target;
		this.publishStateBeforeDelete = null;
		this.deletedAt = null;
		this.updatedAt = now;
	}

	public boolean markPermanent(Instant now) {
		if (this.isPermanentlyDeleted) {
			return false;
		}
		this.isPermanentlyDeleted = true;
		this.updatedAt = now;
		return true;
	}

	public void recordPointDeduction(int deducted) {
		this.isPointsDeducted = true;
		this.deductedPoints = deducted;
	}

	public void markEmbeddingNeeded() {
		this.needsEmbedding = true;
	}

	public void applyEmbedding(long expectedTextVersion, float[] vector) {
		if (this.textVersion != expectedTextVersion) {
			throw new IllegalStateException("textVersion đã thay đổi");
		}
		this.embedding = vector;
		this.embeddingTextVersion = expectedTextVersion;
		this.needsEmbedding = false;
	}
}
