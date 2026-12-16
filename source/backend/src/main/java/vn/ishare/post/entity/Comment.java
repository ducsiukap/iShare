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
import vn.ishare.administration.entity.Warning;
import vn.ishare.ai.entity.AiDecisionLog;
import vn.ishare.notification.entity.Notification;
import vn.ishare.post.entity.Mention;
import vn.ishare.post.entity.Post;
import vn.ishare.post.entity.Upvote;
import vn.ishare.post.enums.CommentModState;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "comments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Comment {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "content", nullable = false, columnDefinition = "text")
	private String content;

	@Column(name = "published_at", nullable = false, columnDefinition = "timestamptz")
	private Instant publishedAt;

	@Column(name = "edited_at", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant editedAt;

	@Enumerated(EnumType.STRING)
	@Column(name = "mod_state", nullable = false, length = 30)
	private CommentModState modState;

	@Column(name = "deleted_at", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant deletedAt;

	@Column(name = "scanned_at", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant scannedAt;

	@Column(name = "is_removed_from_group", nullable = false)
	private boolean isRemovedFromGroup;

	@Column(name = "is_points_deducted", nullable = false)
	private boolean isPointsDeducted;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "post_id", nullable = false)
	private @Nullable Post post;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "author_id", nullable = false)
	private @Nullable User author;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "parent_comment_id", nullable = true)
	private @Nullable Comment parentComment;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "replied_to_id", nullable = true)
	private @Nullable Comment repliedTo;

	@OneToMany(mappedBy = "comment", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Mention> mentions = new ArrayList<>();

	@OneToMany(mappedBy = "parentComment", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Comment> replies = new ArrayList<>();

	@OneToMany(mappedBy = "repliedTo", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Comment> repliesToThisComment = new ArrayList<>();

	@OneToMany(mappedBy = "comment", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Notification> notificationsByComment = new ArrayList<>();

	@OneToMany(mappedBy = "comment", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<ReportCase> reportCasesByComment = new ArrayList<>();

	@OneToMany(mappedBy = "comment", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Warning> warningsByComment = new ArrayList<>();

	@OneToMany(mappedBy = "comment", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Upvote> upvotes = new ArrayList<>();

	@OneToMany(mappedBy = "comment", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<AiDecisionLog> aiDecisionLogsByComment = new ArrayList<>();

	public Comment(
		String content,
		Instant publishedAt,
		@Nullable Instant editedAt,
		CommentModState modState,
		@Nullable Instant deletedAt,
		@Nullable Instant scannedAt,
		boolean isRemovedFromGroup,
		boolean isPointsDeducted,
		Post post,
		User author,
		@Nullable Comment parentComment,
		@Nullable Comment repliedTo) {
		Objects.requireNonNull(content, "Trường content không được trống");
		Objects.requireNonNull(publishedAt, "Trường publishedAt không được trống");
		Objects.requireNonNull(modState, "Trường modState không được trống");
		validatePost(post);
		validateAuthor(author);
		validateParentComment(parentComment);
		validateRepliedTo(repliedTo);
		this.content = content;
		this.publishedAt = publishedAt;
		this.editedAt = editedAt;
		this.modState = modState;
		this.deletedAt = deletedAt;
		this.scannedAt = scannedAt;
		this.isRemovedFromGroup = isRemovedFromGroup;
		this.isPointsDeducted = isPointsDeducted;
		changePost(post);
		changeAuthor(author);
		changeParentComment(parentComment);
		changeRepliedTo(repliedTo);
	}

	private void validatePost(@Nullable Post value) {
		Objects.requireNonNull(value, "Quan hệ post không được trống");
		if (value != null) value.getComments().size();
		if (post != null) post.getComments().size();
	}

	public boolean referencesPost(@Nullable Post value) {
		return sameRow(post, value, Post::getId);
	}

	public void changePost(@Nullable Post value) {
		validatePost(value);
		if (sameRow(post, value, Post::getId)) {
			if (value != null) value.linkComments(this);
			return;
		}
		Post previous = post;
		post = value;
		if (previous != null) previous.unlinkComments(this);
		if (value != null) value.linkComments(this);
	}

	private void validateAuthor(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ author không được trống");
		if (value != null) value.getCommentsByAuthor().size();
		if (author != null) author.getCommentsByAuthor().size();
	}

	public boolean referencesAuthor(@Nullable User value) {
		return sameRow(author, value, User::getId);
	}

	public void changeAuthor(@Nullable User value) {
		validateAuthor(value);
		if (sameRow(author, value, User::getId)) {
			if (value != null) value.linkCommentsByAuthor(this);
			return;
		}
		User previous = author;
		author = value;
		if (previous != null) previous.unlinkCommentsByAuthor(this);
		if (value != null) value.linkCommentsByAuthor(this);
	}

	private void validateParentComment(@Nullable Comment value) {
		if (sameRow(this, value, Comment::getId)) throw new IllegalArgumentException("Không được tự tham chiếu ở parentComment");
		if (value != null) value.getReplies().size();
		if (parentComment != null) parentComment.getReplies().size();
	}

	public boolean referencesParentComment(@Nullable Comment value) {
		return sameRow(parentComment, value, Comment::getId);
	}

	public void changeParentComment(@Nullable Comment value) {
		validateParentComment(value);
		if (sameRow(parentComment, value, Comment::getId)) {
			if (value != null) value.linkReplies(this);
			return;
		}
		Comment previous = parentComment;
		parentComment = value;
		if (previous != null) previous.unlinkReplies(this);
		if (value != null) value.linkReplies(this);
	}

	private void validateRepliedTo(@Nullable Comment value) {
		if (sameRow(this, value, Comment::getId)) throw new IllegalArgumentException("Không được tự tham chiếu ở repliedTo");
		if (value != null) value.getRepliesToThisComment().size();
		if (repliedTo != null) repliedTo.getRepliesToThisComment().size();
	}

	public boolean referencesRepliedTo(@Nullable Comment value) {
		return sameRow(repliedTo, value, Comment::getId);
	}

	public void changeRepliedTo(@Nullable Comment value) {
		validateRepliedTo(value);
		if (sameRow(repliedTo, value, Comment::getId)) {
			if (value != null) value.linkRepliesToThisComment(this);
			return;
		}
		Comment previous = repliedTo;
		repliedTo = value;
		if (previous != null) previous.unlinkRepliesToThisComment(this);
		if (value != null) value.linkRepliesToThisComment(this);
	}

	public List<Mention> getMentions() {
		return Collections.unmodifiableList(mentions);
	}

	public void addToMentions(Mention value) {
		Objects.requireNonNull(value).changeComment(this);
	}

	public void removeFromMentions(Mention value) {
		Objects.requireNonNull(value);
		if (value.referencesComment(this)) value.changeComment(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkMentions(Mention value) {
		Objects.requireNonNull(value);
		if (!value.referencesComment(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (mentions.stream().noneMatch(item -> sameRow(item, value, Mention::getId))) mentions.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkMentions(Mention value) {
		Objects.requireNonNull(value);
		if (value.referencesComment(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (mentions.stream().anyMatch(item -> sameRow(item, value, Mention::getId) && item.referencesComment(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		mentions.removeIf(item -> sameRow(item, value, Mention::getId));
	}

	public List<Comment> getReplies() {
		return Collections.unmodifiableList(replies);
	}

	public void addToReplies(Comment value) {
		Objects.requireNonNull(value).changeParentComment(this);
	}

	public void removeFromReplies(Comment value) {
		Objects.requireNonNull(value);
		if (value.referencesParentComment(this)) value.changeParentComment(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkReplies(Comment value) {
		Objects.requireNonNull(value);
		if (!value.referencesParentComment(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (replies.stream().noneMatch(item -> sameRow(item, value, Comment::getId))) replies.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkReplies(Comment value) {
		Objects.requireNonNull(value);
		if (value.referencesParentComment(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (replies.stream().anyMatch(item -> sameRow(item, value, Comment::getId) && item.referencesParentComment(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		replies.removeIf(item -> sameRow(item, value, Comment::getId));
	}

	public List<Comment> getRepliesToThisComment() {
		return Collections.unmodifiableList(repliesToThisComment);
	}

	public void addToRepliesToThisComment(Comment value) {
		Objects.requireNonNull(value).changeRepliedTo(this);
	}

	public void removeFromRepliesToThisComment(Comment value) {
		Objects.requireNonNull(value);
		if (value.referencesRepliedTo(this)) value.changeRepliedTo(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkRepliesToThisComment(Comment value) {
		Objects.requireNonNull(value);
		if (!value.referencesRepliedTo(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (repliesToThisComment.stream().noneMatch(item -> sameRow(item, value, Comment::getId))) repliesToThisComment.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkRepliesToThisComment(Comment value) {
		Objects.requireNonNull(value);
		if (value.referencesRepliedTo(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (repliesToThisComment.stream().anyMatch(item -> sameRow(item, value, Comment::getId) && item.referencesRepliedTo(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		repliesToThisComment.removeIf(item -> sameRow(item, value, Comment::getId));
	}

	public List<Notification> getNotificationsByComment() {
		return Collections.unmodifiableList(notificationsByComment);
	}

	public void addToNotificationsByComment(Notification value) {
		Objects.requireNonNull(value).changeComment(this);
	}

	public void removeFromNotificationsByComment(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesComment(this)) value.changeComment(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkNotificationsByComment(Notification value) {
		Objects.requireNonNull(value);
		if (!value.referencesComment(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationsByComment.stream().noneMatch(item -> sameRow(item, value, Notification::getId))) notificationsByComment.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkNotificationsByComment(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesComment(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationsByComment.stream().anyMatch(item -> sameRow(item, value, Notification::getId) && item.referencesComment(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		notificationsByComment.removeIf(item -> sameRow(item, value, Notification::getId));
	}

	public List<ReportCase> getReportCasesByComment() {
		return Collections.unmodifiableList(reportCasesByComment);
	}

	public void addToReportCasesByComment(ReportCase value) {
		Objects.requireNonNull(value).changeComment(this);
	}

	public void removeFromReportCasesByComment(ReportCase value) {
		Objects.requireNonNull(value);
		if (value.referencesComment(this)) value.changeComment(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkReportCasesByComment(ReportCase value) {
		Objects.requireNonNull(value);
		if (!value.referencesComment(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (reportCasesByComment.stream().noneMatch(item -> sameRow(item, value, ReportCase::getId))) reportCasesByComment.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkReportCasesByComment(ReportCase value) {
		Objects.requireNonNull(value);
		if (value.referencesComment(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (reportCasesByComment.stream().anyMatch(item -> sameRow(item, value, ReportCase::getId) && item.referencesComment(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		reportCasesByComment.removeIf(item -> sameRow(item, value, ReportCase::getId));
	}

	public List<Warning> getWarningsByComment() {
		return Collections.unmodifiableList(warningsByComment);
	}

	public void addToWarningsByComment(Warning value) {
		Objects.requireNonNull(value).changeComment(this);
	}

	public void removeFromWarningsByComment(Warning value) {
		Objects.requireNonNull(value);
		if (value.referencesComment(this)) value.changeComment(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkWarningsByComment(Warning value) {
		Objects.requireNonNull(value);
		if (!value.referencesComment(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (warningsByComment.stream().noneMatch(item -> sameRow(item, value, Warning::getId))) warningsByComment.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkWarningsByComment(Warning value) {
		Objects.requireNonNull(value);
		if (value.referencesComment(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (warningsByComment.stream().anyMatch(item -> sameRow(item, value, Warning::getId) && item.referencesComment(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		warningsByComment.removeIf(item -> sameRow(item, value, Warning::getId));
	}

	public List<Upvote> getUpvotes() {
		return Collections.unmodifiableList(upvotes);
	}

	public void addToUpvotes(Upvote value) {
		Objects.requireNonNull(value).changeComment(this);
	}

	public void removeFromUpvotes(Upvote value) {
		Objects.requireNonNull(value);
		if (value.referencesComment(this)) value.changeComment(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkUpvotes(Upvote value) {
		Objects.requireNonNull(value);
		if (!value.referencesComment(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (upvotes.stream().noneMatch(item -> sameRow(item, value, Upvote::getId))) upvotes.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkUpvotes(Upvote value) {
		Objects.requireNonNull(value);
		if (value.referencesComment(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (upvotes.stream().anyMatch(item -> sameRow(item, value, Upvote::getId) && item.referencesComment(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		upvotes.removeIf(item -> sameRow(item, value, Upvote::getId));
	}

	public List<AiDecisionLog> getAiDecisionLogsByComment() {
		return Collections.unmodifiableList(aiDecisionLogsByComment);
	}

	public void addToAiDecisionLogsByComment(AiDecisionLog value) {
		Objects.requireNonNull(value).changeComment(this);
	}

	public void removeFromAiDecisionLogsByComment(AiDecisionLog value) {
		Objects.requireNonNull(value);
		if (value.referencesComment(this)) value.changeComment(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkAiDecisionLogsByComment(AiDecisionLog value) {
		Objects.requireNonNull(value);
		if (!value.referencesComment(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (aiDecisionLogsByComment.stream().noneMatch(item -> sameRow(item, value, AiDecisionLog::getId))) aiDecisionLogsByComment.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkAiDecisionLogsByComment(AiDecisionLog value) {
		Objects.requireNonNull(value);
		if (value.referencesComment(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (aiDecisionLogsByComment.stream().anyMatch(item -> sameRow(item, value, AiDecisionLog::getId) && item.referencesComment(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		aiDecisionLogsByComment.removeIf(item -> sameRow(item, value, AiDecisionLog::getId));
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}

	/** Creates a comment without initializing inverse collections on hot Post/User parents. */
	public static Comment create(
		String content,
		Post post,
		User author,
		@Nullable Comment parentComment,
		@Nullable Comment repliedTo,
		Instant now) {
		Objects.requireNonNull(content, "Trường content không được trống");
		Objects.requireNonNull(post, "Quan hệ post không được trống");
		Objects.requireNonNull(author, "Quan hệ author không được trống");
		Objects.requireNonNull(now, "Trường now không được trống");
		Comment c = new Comment();
		c.content = content;
		c.publishedAt = now;
		c.modState = CommentModState.NORMAL;
		c.post = post;
		c.author = author;
		c.parentComment = parentComment;
		c.repliedTo = repliedTo;
		return c;
	}

	public void editContent(String content, Instant now) {
		if (!Objects.equals(this.content, content)) {
			this.scannedAt = null;
		}
		this.content = Objects.requireNonNull(content);
		this.editedAt = now;
	}

	public void softDelete(Instant now) {
		if (this.deletedAt == null) {
			this.deletedAt = now;
		}
	}

	public void applyScan(CommentModState targetState, Instant now) {
		this.modState = Objects.requireNonNull(targetState);
		this.scannedAt = now;
	}

	public void markPointsDeducted() {
		this.isPointsDeducted = true;
	}

	public boolean removeFromGroup() {
		if (this.isRemovedFromGroup) {
			return false;
		}
		this.isRemovedFromGroup = true;
		return true;
	}
}
