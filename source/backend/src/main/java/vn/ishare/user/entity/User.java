package vn.ishare.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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
import org.jspecify.annotations.Nullable;
import vn.ishare.administration.entity.Appeal;
import vn.ishare.administration.entity.Ban;
import vn.ishare.administration.entity.BannerDismissal;
import vn.ishare.administration.entity.Proposal;
import vn.ishare.administration.entity.Report;
import vn.ishare.administration.entity.ReportCase;
import vn.ishare.administration.entity.Warning;
import vn.ishare.chat.entity.ChatJoinRequest;
import vn.ishare.chat.entity.ChatMemberProposal;
import vn.ishare.chat.entity.ConversationMember;
import vn.ishare.chat.entity.Message;
import vn.ishare.group.entity.Group;
import vn.ishare.group.entity.GroupJoinBlock;
import vn.ishare.group.entity.GroupJoinRequest;
import vn.ishare.group.entity.GroupMember;
import vn.ishare.interaction.entity.Bookmark;
import vn.ishare.interaction.entity.Follow;
import vn.ishare.notification.entity.CountedUpvoter;
import vn.ishare.notification.entity.MutedConversation;
import vn.ishare.notification.entity.MutedPost;
import vn.ishare.notification.entity.Notification;
import vn.ishare.notification.entity.NotificationEmail;
import vn.ishare.notification.entity.NotificationSetting;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Mention;
import vn.ishare.post.entity.PollSelection;
import vn.ishare.post.entity.Post;
import vn.ishare.post.entity.Upvote;
import vn.ishare.statistics.entity.EarnedBadge;
import vn.ishare.statistics.entity.EarnedTitle;
import vn.ishare.statistics.entity.LeaderboardEntry;
import vn.ishare.topic.entity.TopicSuggestion;
import vn.ishare.user.entity.LoginSession;
import vn.ishare.user.entity.MagicLink;
import vn.ishare.user.entity.PolicyConsent;
import vn.ishare.user.entity.Profile;
import vn.ishare.user.entity.ReactivationCode;
import vn.ishare.user.entity.UserWarningStatus;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.enums.UserRole;
import vn.ishare.user.enums.VerificationLevel;

/**
 * Relationship changes use the owning-side helpers; inverse collections are
 * read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case
 * transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "users", indexes = @jakarta.persistence.Index(name="ix_users_lifecycle_candidates",columnList="status,deactivated_at,id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "email", nullable = true, unique = true, columnDefinition = "text")
	private @Nullable String email;

	@Column(name = "password", nullable = true, columnDefinition = "text")
	private @Nullable String password;

	@Column(name = "username", nullable = true, unique = true, length = 20)
	private @Nullable String username;

	@Column(name = "display_name", nullable = true, length = 50)
	private @Nullable String displayName;

	@Enumerated(EnumType.STRING)
	@Column(name = "role", nullable = false, length = 30)
	private UserRole role;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private AccountStatus status;

	@Enumerated(EnumType.STRING)
	@Column(name = "verification_level", nullable = false, length = 30)
	private VerificationLevel verificationLevel;

	@Column(name = "google_link", nullable = true, unique = true, length = 255)
	private @Nullable String googleLink;

	@Column(name = "deactivated_at", nullable = true, columnDefinition = "timestamptz")
	private @Nullable Instant deactivatedAt;

	@Column(name = "created_at", nullable = false, columnDefinition = "timestamptz")
	private Instant createdAt;

	@Column(name = "is_root", nullable = false)
	private boolean isRoot;

	@Column(name = "total_points", nullable = false)
	private int totalPoints;

	@OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<MagicLink> magicLinks = new ArrayList<>();

	@OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<ReactivationCode> reactivationCodes = new ArrayList<>();

	@OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<LoginSession> loginSessions = new ArrayList<>();

	@OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<PolicyConsent> policyConsents = new ArrayList<>();

	@OneToMany(mappedBy = "mentionedUser", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Mention> mentionsByMentionedUser = new ArrayList<>();

	@OneToOne(mappedBy = "user", fetch = FetchType.LAZY)
	private @Nullable Profile profile;

	@OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Bookmark> bookmarks = new ArrayList<>();

	@OneToMany(mappedBy = "author", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Post> postsByAuthor = new ArrayList<>();

	@OneToMany(mappedBy = "voter", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<PollSelection> pollSelectionsByVoter = new ArrayList<>();

	@OneToMany(mappedBy = "author", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Comment> commentsByAuthor = new ArrayList<>();

	@OneToMany(mappedBy = "author", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<TopicSuggestion> topicSuggestionsByAuthor = new ArrayList<>();

	@OneToMany(mappedBy = "recipient", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Notification> notificationsByRecipient = new ArrayList<>();

	@OneToMany(mappedBy = "actor", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Notification> notificationsByActor = new ArrayList<>();

	@OneToMany(mappedBy = "upvoter", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<CountedUpvoter> countedUpvotersByUpvoter = new ArrayList<>();

	@OneToMany(mappedBy = "follower", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Follow> followsByFollower = new ArrayList<>();

	@OneToMany(mappedBy = "followedUser", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Follow> followsByFollowedUser = new ArrayList<>();

	@OneToMany(mappedBy = "recipient", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<NotificationEmail> notificationEmailsByRecipient = new ArrayList<>();

	@OneToOne(mappedBy = "user", fetch = FetchType.LAZY)
	private @Nullable NotificationSetting notificationSetting;

	@OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<MutedPost> mutedPosts = new ArrayList<>();

	@OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<MutedConversation> mutedConversations = new ArrayList<>();

	@OneToMany(mappedBy = "reporter", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Report> reportsByReporter = new ArrayList<>();

	@OneToMany(mappedBy = "reportedUser", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<ReportCase> reportCasesByReportedUser = new ArrayList<>();

	@OneToMany(mappedBy = "holder", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<ReportCase> reportCasesByHolder = new ArrayList<>();

	@OneToMany(mappedBy = "concludedBy", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<ReportCase> reportCasesByConcludedBy = new ArrayList<>();

	@OneToMany(mappedBy = "warnedUser", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Warning> warningsByWarnedUser = new ArrayList<>();

	@OneToMany(mappedBy = "issuedBy", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Warning> warningsByIssuedBy = new ArrayList<>();

	@OneToOne(mappedBy = "user", fetch = FetchType.LAZY)
	private @Nullable UserWarningStatus userWarningStatusByUser;

	@OneToMany(mappedBy = "bannedUser", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Ban> bansByBannedUser = new ArrayList<>();

	@OneToMany(mappedBy = "bannedBy", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Ban> bansByBannedBy = new ArrayList<>();

	@OneToMany(mappedBy = "appellant", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Appeal> appealsByAppellant = new ArrayList<>();

	@OneToMany(mappedBy = "holder", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Appeal> appealsByHolder = new ArrayList<>();

	@OneToMany(mappedBy = "concludedBy", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Appeal> appealsByConcludedBy = new ArrayList<>();

	@OneToMany(mappedBy = "sender", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Proposal> proposalsBySender = new ArrayList<>();

	@OneToMany(mappedBy = "nominee", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Proposal> proposalsByNominee = new ArrayList<>();

	@OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<BannerDismissal> bannerDismissalsByUser = new ArrayList<>();

	@OneToMany(mappedBy = "creator", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Group> groupsByCreator = new ArrayList<>();

	@OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<GroupMember> groupMembersByUser = new ArrayList<>();

	@OneToMany(mappedBy = "blockedUser", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<GroupJoinBlock> groupJoinBlocksByBlockedUser = new ArrayList<>();

	@OneToMany(mappedBy = "requester", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<GroupJoinRequest> groupJoinRequestsByRequester = new ArrayList<>();

	@OneToMany(mappedBy = "upvoter", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Upvote> upvotesByUpvoter = new ArrayList<>();

	@OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<EarnedBadge> earnedBadges = new ArrayList<>();

	@OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<EarnedTitle> earnedTitlesByUser = new ArrayList<>();

	@OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<LeaderboardEntry> leaderboardEntriesByUser = new ArrayList<>();

	@OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<ConversationMember> conversationMembersByUser = new ArrayList<>();

	@OneToMany(mappedBy = "sender", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Message> messagesBySender = new ArrayList<>();

	@OneToMany(mappedBy = "proposedUser", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<ChatMemberProposal> chatMemberProposalsByProposedUser = new ArrayList<>();

	@OneToMany(mappedBy = "proposer", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<ChatMemberProposal> chatMemberProposalsByProposer = new ArrayList<>();

	@OneToMany(mappedBy = "requester", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<ChatJoinRequest> chatJoinRequestsByRequester = new ArrayList<>();

	public User(
			@Nullable String email,
			@Nullable String password,
			@Nullable String username,
			@Nullable String displayName,
			UserRole role,
			AccountStatus status,
			VerificationLevel verificationLevel,
			@Nullable String googleLink,
			@Nullable Instant deactivatedAt,
			Instant createdAt,
			boolean isRoot,
			int totalPoints) {
		Objects.requireNonNull(role, "Trường role không được trống");
		Objects.requireNonNull(status, "Trường status không được trống");
		Objects.requireNonNull(verificationLevel, "Trường verificationLevel không được trống");
		Objects.requireNonNull(createdAt, "Trường createdAt không được trống");
		this.email = email;
		this.password = password;
		this.username = username;
		this.displayName = displayName;
		this.role = role;
		this.status = status;
		this.verificationLevel = verificationLevel;
		this.googleLink = googleLink;
		this.deactivatedAt = deactivatedAt;
		this.createdAt = createdAt;
		this.isRoot = isRoot;
		this.totalPoints = totalPoints;
	}

	/**
	 * Monotonic transition; caller owns proof, account and transaction admission.
	 */
	/**
	 * Trusted User-owner admission must run before linking; an existing subject is
	 * immutable.
	 */
	public void linkGoogleSubject(String subject) {
		Objects.requireNonNull(subject);
		if (subject.isBlank() || subject.length() > 255)
			throw new IllegalArgumentException("Google subject không hợp lệ");
		if (googleLink != null && !googleLink.equals(subject))
			throw new IllegalStateException("Google subject đã được liên kết");
		googleLink = subject;
		verifyEmail();
	}

	public void verifyEmail() {
		if (verificationLevel == VerificationLevel.NONE)
			verificationLevel = VerificationLevel.EMAIL_VERIFIED;
	}

	/**
	 * Values are validated by the owner service before this atomic identity
	 * transition.
	 */
	public void completeSetup(String username, String displayName) {
		if (verificationLevel != VerificationLevel.EMAIL_VERIFIED)
			throw new IllegalStateException("Tài khoản chưa ở bước thiết lập");
		Objects.requireNonNull(username);
		Objects.requireNonNull(displayName);
		this.username = username;
		this.displayName = displayName;
		this.verificationLevel = VerificationLevel.SETUP_COMPLETED;
	}

	public List<MagicLink> getMagicLinks() {
		return Collections.unmodifiableList(magicLinks);
	}

	public void addToMagicLinks(MagicLink value) {
		Objects.requireNonNull(value).changeUser(this);
	}

	public void removeFromMagicLinks(MagicLink value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			value.changeUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkMagicLinks(MagicLink value) {
		Objects.requireNonNull(value);
		if (!value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (magicLinks.stream().noneMatch(item -> sameRow(item, value, MagicLink::getId)))
			magicLinks.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkMagicLinks(MagicLink value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (magicLinks.stream().anyMatch(item -> sameRow(item, value, MagicLink::getId) && item.referencesUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		magicLinks.removeIf(item -> sameRow(item, value, MagicLink::getId));
	}

	public List<ReactivationCode> getReactivationCodes() {
		return Collections.unmodifiableList(reactivationCodes);
	}

	public void addToReactivationCodes(ReactivationCode value) {
		Objects.requireNonNull(value).changeUser(this);
	}

	public void removeFromReactivationCodes(ReactivationCode value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			value.changeUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkReactivationCodes(ReactivationCode value) {
		Objects.requireNonNull(value);
		if (!value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (reactivationCodes.stream().noneMatch(item -> sameRow(item, value, ReactivationCode::getId)))
			reactivationCodes.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkReactivationCodes(ReactivationCode value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (reactivationCodes.stream()
				.anyMatch(item -> sameRow(item, value, ReactivationCode::getId) && item.referencesUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		reactivationCodes.removeIf(item -> sameRow(item, value, ReactivationCode::getId));
	}

	public List<LoginSession> getLoginSessions() {
		return Collections.unmodifiableList(loginSessions);
	}

	/**
	 * Owner service calls only after deleting/flushing these session rows in the
	 * same transaction.
	 */
	public void forgetDeletedLoginSessions(java.util.Collection<Long> deletedIds) {
		if (!jakarta.persistence.Persistence.getPersistenceUtil().isLoaded(this, "loginSessions"))
			return;
		loginSessions.removeIf(row -> row.getId() != null && deletedIds.contains(row.getId()));
	}

	public void addToLoginSessions(LoginSession value) {
		Objects.requireNonNull(value).changeUser(this);
	}

	public void removeFromLoginSessions(LoginSession value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			value.changeUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkLoginSessions(LoginSession value) {
		Objects.requireNonNull(value);
		if (!value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (loginSessions.stream().noneMatch(item -> sameRow(item, value, LoginSession::getId)))
			loginSessions.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkLoginSessions(LoginSession value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (loginSessions.stream()
				.anyMatch(item -> sameRow(item, value, LoginSession::getId) && item.referencesUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		loginSessions.removeIf(item -> sameRow(item, value, LoginSession::getId));
	}

	public List<PolicyConsent> getPolicyConsents() {
		return Collections.unmodifiableList(policyConsents);
	}

	public void addToPolicyConsents(PolicyConsent value) {
		Objects.requireNonNull(value).changeUser(this);
	}

	public void removeFromPolicyConsents(PolicyConsent value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			value.changeUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkPolicyConsents(PolicyConsent value) {
		Objects.requireNonNull(value);
		if (!value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (policyConsents.stream().noneMatch(item -> sameRow(item, value, PolicyConsent::getId)))
			policyConsents.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkPolicyConsents(PolicyConsent value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (policyConsents.stream()
				.anyMatch(item -> sameRow(item, value, PolicyConsent::getId) && item.referencesUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		policyConsents.removeIf(item -> sameRow(item, value, PolicyConsent::getId));
	}

	public List<Mention> getMentionsByMentionedUser() {
		return Collections.unmodifiableList(mentionsByMentionedUser);
	}

	public void addToMentionsByMentionedUser(Mention value) {
		Objects.requireNonNull(value).changeMentionedUser(this);
	}

	public void removeFromMentionsByMentionedUser(Mention value) {
		Objects.requireNonNull(value);
		if (value.referencesMentionedUser(this))
			value.changeMentionedUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkMentionsByMentionedUser(Mention value) {
		Objects.requireNonNull(value);
		if (!value.referencesMentionedUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (mentionsByMentionedUser.stream().noneMatch(item -> sameRow(item, value, Mention::getId)))
			mentionsByMentionedUser.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkMentionsByMentionedUser(Mention value) {
		Objects.requireNonNull(value);
		if (value.referencesMentionedUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (mentionsByMentionedUser.stream()
				.anyMatch(item -> sameRow(item, value, Mention::getId) && item.referencesMentionedUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		mentionsByMentionedUser.removeIf(item -> sameRow(item, value, Mention::getId));
	}

	public void changeProfile(@Nullable Profile value) {
		if (value != null) {
			value.changeUser(this);
		} else if (profile != null) {
			profile.changeUser(null);
		}
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkProfile(Profile value) {
		Objects.requireNonNull(value);
		if (!value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (profile != null && !sameRow(profile, value, Profile::getId))
			throw new IllegalStateException("Quan hệ profile đã có đối tượng khác");
		profile = value;
	}

	/** Clears an inverse reference only after its owner has moved or detached. */
	public void unlinkProfile(Profile value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (profile != null && sameRow(profile, value, Profile::getId) && profile.referencesUser(this))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		if (sameRow(profile, value, Profile::getId))
			profile = null;
	}

	public List<Bookmark> getBookmarks() {
		return Collections.unmodifiableList(bookmarks);
	}

	public void addToBookmarks(Bookmark value) {
		Objects.requireNonNull(value).changeUser(this);
	}

	public void removeFromBookmarks(Bookmark value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			value.changeUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkBookmarks(Bookmark value) {
		Objects.requireNonNull(value);
		if (!value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (bookmarks.stream().noneMatch(item -> sameRow(item, value, Bookmark::getId)))
			bookmarks.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkBookmarks(Bookmark value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (bookmarks.stream().anyMatch(item -> sameRow(item, value, Bookmark::getId) && item.referencesUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		bookmarks.removeIf(item -> sameRow(item, value, Bookmark::getId));
	}

	public List<Post> getPostsByAuthor() {
		return Collections.unmodifiableList(postsByAuthor);
	}

	public void addToPostsByAuthor(Post value) {
		Objects.requireNonNull(value).changeAuthor(this);
	}

	public void removeFromPostsByAuthor(Post value) {
		Objects.requireNonNull(value);
		if (value.referencesAuthor(this))
			value.changeAuthor(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkPostsByAuthor(Post value) {
		Objects.requireNonNull(value);
		if (!value.referencesAuthor(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (postsByAuthor.stream().noneMatch(item -> sameRow(item, value, Post::getId)))
			postsByAuthor.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkPostsByAuthor(Post value) {
		Objects.requireNonNull(value);
		if (value.referencesAuthor(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (postsByAuthor.stream().anyMatch(item -> sameRow(item, value, Post::getId) && item.referencesAuthor(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		postsByAuthor.removeIf(item -> sameRow(item, value, Post::getId));
	}

	public List<PollSelection> getPollSelectionsByVoter() {
		return Collections.unmodifiableList(pollSelectionsByVoter);
	}

	public void addToPollSelectionsByVoter(PollSelection value) {
		Objects.requireNonNull(value).changeVoter(this);
	}

	public void removeFromPollSelectionsByVoter(PollSelection value) {
		Objects.requireNonNull(value);
		if (value.referencesVoter(this))
			value.changeVoter(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkPollSelectionsByVoter(PollSelection value) {
		Objects.requireNonNull(value);
		if (!value.referencesVoter(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (pollSelectionsByVoter.stream().noneMatch(item -> sameRow(item, value, PollSelection::getId)))
			pollSelectionsByVoter.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkPollSelectionsByVoter(PollSelection value) {
		Objects.requireNonNull(value);
		if (value.referencesVoter(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (pollSelectionsByVoter.stream()
				.anyMatch(item -> sameRow(item, value, PollSelection::getId) && item.referencesVoter(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		pollSelectionsByVoter.removeIf(item -> sameRow(item, value, PollSelection::getId));
	}

	public List<Comment> getCommentsByAuthor() {
		return Collections.unmodifiableList(commentsByAuthor);
	}

	public void addToCommentsByAuthor(Comment value) {
		Objects.requireNonNull(value).changeAuthor(this);
	}

	public void removeFromCommentsByAuthor(Comment value) {
		Objects.requireNonNull(value);
		if (value.referencesAuthor(this))
			value.changeAuthor(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkCommentsByAuthor(Comment value) {
		Objects.requireNonNull(value);
		if (!value.referencesAuthor(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (commentsByAuthor.stream().noneMatch(item -> sameRow(item, value, Comment::getId)))
			commentsByAuthor.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkCommentsByAuthor(Comment value) {
		Objects.requireNonNull(value);
		if (value.referencesAuthor(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (commentsByAuthor.stream()
				.anyMatch(item -> sameRow(item, value, Comment::getId) && item.referencesAuthor(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		commentsByAuthor.removeIf(item -> sameRow(item, value, Comment::getId));
	}

	public List<TopicSuggestion> getTopicSuggestionsByAuthor() {
		return Collections.unmodifiableList(topicSuggestionsByAuthor);
	}

	public void addToTopicSuggestionsByAuthor(TopicSuggestion value) {
		Objects.requireNonNull(value).changeAuthor(this);
	}

	public void removeFromTopicSuggestionsByAuthor(TopicSuggestion value) {
		Objects.requireNonNull(value);
		if (value.referencesAuthor(this))
			value.changeAuthor(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkTopicSuggestionsByAuthor(TopicSuggestion value) {
		Objects.requireNonNull(value);
		if (!value.referencesAuthor(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (topicSuggestionsByAuthor.stream().noneMatch(item -> sameRow(item, value, TopicSuggestion::getId)))
			topicSuggestionsByAuthor.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkTopicSuggestionsByAuthor(TopicSuggestion value) {
		Objects.requireNonNull(value);
		if (value.referencesAuthor(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (topicSuggestionsByAuthor.stream()
				.anyMatch(item -> sameRow(item, value, TopicSuggestion::getId) && item.referencesAuthor(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		topicSuggestionsByAuthor.removeIf(item -> sameRow(item, value, TopicSuggestion::getId));
	}

	public List<Notification> getNotificationsByRecipient() {
		return Collections.unmodifiableList(notificationsByRecipient);
	}

	public void addToNotificationsByRecipient(Notification value) {
		Objects.requireNonNull(value).changeRecipient(this);
	}

	public void removeFromNotificationsByRecipient(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesRecipient(this))
			value.changeRecipient(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkNotificationsByRecipient(Notification value) {
		Objects.requireNonNull(value);
		if (!value.referencesRecipient(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationsByRecipient.stream().noneMatch(item -> sameRow(item, value, Notification::getId)))
			notificationsByRecipient.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkNotificationsByRecipient(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesRecipient(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationsByRecipient.stream()
				.anyMatch(item -> sameRow(item, value, Notification::getId) && item.referencesRecipient(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		notificationsByRecipient.removeIf(item -> sameRow(item, value, Notification::getId));
	}

	public List<Notification> getNotificationsByActor() {
		return Collections.unmodifiableList(notificationsByActor);
	}

	public void addToNotificationsByActor(Notification value) {
		Objects.requireNonNull(value).changeActor(this);
	}

	public void removeFromNotificationsByActor(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesActor(this))
			value.changeActor(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkNotificationsByActor(Notification value) {
		Objects.requireNonNull(value);
		if (!value.referencesActor(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationsByActor.stream().noneMatch(item -> sameRow(item, value, Notification::getId)))
			notificationsByActor.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkNotificationsByActor(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesActor(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationsByActor.stream()
				.anyMatch(item -> sameRow(item, value, Notification::getId) && item.referencesActor(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		notificationsByActor.removeIf(item -> sameRow(item, value, Notification::getId));
	}

	public List<CountedUpvoter> getCountedUpvotersByUpvoter() {
		return Collections.unmodifiableList(countedUpvotersByUpvoter);
	}

	public void addToCountedUpvotersByUpvoter(CountedUpvoter value) {
		Objects.requireNonNull(value).changeUpvoter(this);
	}

	public void removeFromCountedUpvotersByUpvoter(CountedUpvoter value) {
		Objects.requireNonNull(value);
		if (value.referencesUpvoter(this))
			value.changeUpvoter(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkCountedUpvotersByUpvoter(CountedUpvoter value) {
		Objects.requireNonNull(value);
		if (!value.referencesUpvoter(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (countedUpvotersByUpvoter.stream().noneMatch(item -> sameRow(item, value, CountedUpvoter::getId)))
			countedUpvotersByUpvoter.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkCountedUpvotersByUpvoter(CountedUpvoter value) {
		Objects.requireNonNull(value);
		if (value.referencesUpvoter(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (countedUpvotersByUpvoter.stream()
				.anyMatch(item -> sameRow(item, value, CountedUpvoter::getId) && item.referencesUpvoter(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		countedUpvotersByUpvoter.removeIf(item -> sameRow(item, value, CountedUpvoter::getId));
	}

	public List<Follow> getFollowsByFollower() {
		return Collections.unmodifiableList(followsByFollower);
	}

	public void addToFollowsByFollower(Follow value) {
		Objects.requireNonNull(value).changeFollower(this);
	}

	public void removeFromFollowsByFollower(Follow value) {
		Objects.requireNonNull(value);
		if (value.referencesFollower(this))
			value.changeFollower(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkFollowsByFollower(Follow value) {
		Objects.requireNonNull(value);
		if (!value.referencesFollower(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (followsByFollower.stream().noneMatch(item -> sameRow(item, value, Follow::getId)))
			followsByFollower.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkFollowsByFollower(Follow value) {
		Objects.requireNonNull(value);
		if (value.referencesFollower(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (followsByFollower.stream()
				.anyMatch(item -> sameRow(item, value, Follow::getId) && item.referencesFollower(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		followsByFollower.removeIf(item -> sameRow(item, value, Follow::getId));
	}

	public List<Follow> getFollowsByFollowedUser() {
		return Collections.unmodifiableList(followsByFollowedUser);
	}

	public void addToFollowsByFollowedUser(Follow value) {
		Objects.requireNonNull(value).changeFollowedUser(this);
	}

	public void removeFromFollowsByFollowedUser(Follow value) {
		Objects.requireNonNull(value);
		if (value.referencesFollowedUser(this))
			value.changeFollowedUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkFollowsByFollowedUser(Follow value) {
		Objects.requireNonNull(value);
		if (!value.referencesFollowedUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (followsByFollowedUser.stream().noneMatch(item -> sameRow(item, value, Follow::getId)))
			followsByFollowedUser.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkFollowsByFollowedUser(Follow value) {
		Objects.requireNonNull(value);
		if (value.referencesFollowedUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (followsByFollowedUser.stream()
				.anyMatch(item -> sameRow(item, value, Follow::getId) && item.referencesFollowedUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		followsByFollowedUser.removeIf(item -> sameRow(item, value, Follow::getId));
	}

	public List<NotificationEmail> getNotificationEmailsByRecipient() {
		return Collections.unmodifiableList(notificationEmailsByRecipient);
	}

	public void addToNotificationEmailsByRecipient(NotificationEmail value) {
		Objects.requireNonNull(value).changeRecipient(this);
	}

	public void removeFromNotificationEmailsByRecipient(NotificationEmail value) {
		Objects.requireNonNull(value);
		if (value.referencesRecipient(this))
			value.changeRecipient(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkNotificationEmailsByRecipient(NotificationEmail value) {
		Objects.requireNonNull(value);
		if (!value.referencesRecipient(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationEmailsByRecipient.stream().noneMatch(item -> sameRow(item, value, NotificationEmail::getId)))
			notificationEmailsByRecipient.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkNotificationEmailsByRecipient(NotificationEmail value) {
		Objects.requireNonNull(value);
		if (value.referencesRecipient(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationEmailsByRecipient.stream()
				.anyMatch(item -> sameRow(item, value, NotificationEmail::getId) && item.referencesRecipient(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		notificationEmailsByRecipient.removeIf(item -> sameRow(item, value, NotificationEmail::getId));
	}

	public void changeNotificationSetting(@Nullable NotificationSetting value) {
		if (value != null) {
			value.changeUser(this);
		} else if (notificationSetting != null) {
			notificationSetting.changeUser(null);
		}
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkNotificationSetting(NotificationSetting value) {
		Objects.requireNonNull(value);
		if (!value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationSetting != null && !sameRow(notificationSetting, value, NotificationSetting::getId))
			throw new IllegalStateException("Quan hệ notificationSetting đã có đối tượng khác");
		notificationSetting = value;
	}

	/** Clears an inverse reference only after its owner has moved or detached. */
	public void unlinkNotificationSetting(NotificationSetting value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationSetting != null && sameRow(notificationSetting, value, NotificationSetting::getId)
				&& notificationSetting.referencesUser(this))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		if (sameRow(notificationSetting, value, NotificationSetting::getId))
			notificationSetting = null;
	}

	public List<MutedPost> getMutedPosts() {
		return Collections.unmodifiableList(mutedPosts);
	}

	public void addToMutedPosts(MutedPost value) {
		Objects.requireNonNull(value).changeUser(this);
	}

	public void removeFromMutedPosts(MutedPost value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			value.changeUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkMutedPosts(MutedPost value) {
		Objects.requireNonNull(value);
		if (!value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (mutedPosts.stream().noneMatch(item -> sameRow(item, value, MutedPost::getId)))
			mutedPosts.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkMutedPosts(MutedPost value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (mutedPosts.stream().anyMatch(item -> sameRow(item, value, MutedPost::getId) && item.referencesUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		mutedPosts.removeIf(item -> sameRow(item, value, MutedPost::getId));
	}

	public List<MutedConversation> getMutedConversations() {
		return Collections.unmodifiableList(mutedConversations);
	}

	public void addToMutedConversations(MutedConversation value) {
		Objects.requireNonNull(value).changeUser(this);
	}

	public void removeFromMutedConversations(MutedConversation value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			value.changeUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkMutedConversations(MutedConversation value) {
		Objects.requireNonNull(value);
		if (!value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (mutedConversations.stream().noneMatch(item -> sameRow(item, value, MutedConversation::getId)))
			mutedConversations.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkMutedConversations(MutedConversation value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (mutedConversations.stream()
				.anyMatch(item -> sameRow(item, value, MutedConversation::getId) && item.referencesUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		mutedConversations.removeIf(item -> sameRow(item, value, MutedConversation::getId));
	}

	public List<Report> getReportsByReporter() {
		return Collections.unmodifiableList(reportsByReporter);
	}

	public void addToReportsByReporter(Report value) {
		Objects.requireNonNull(value).changeReporter(this);
	}

	public void removeFromReportsByReporter(Report value) {
		Objects.requireNonNull(value);
		if (value.referencesReporter(this))
			value.changeReporter(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkReportsByReporter(Report value) {
		Objects.requireNonNull(value);
		if (!value.referencesReporter(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (reportsByReporter.stream().noneMatch(item -> sameRow(item, value, Report::getId)))
			reportsByReporter.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkReportsByReporter(Report value) {
		Objects.requireNonNull(value);
		if (value.referencesReporter(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (reportsByReporter.stream()
				.anyMatch(item -> sameRow(item, value, Report::getId) && item.referencesReporter(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		reportsByReporter.removeIf(item -> sameRow(item, value, Report::getId));
	}

	public List<ReportCase> getReportCasesByReportedUser() {
		return Collections.unmodifiableList(reportCasesByReportedUser);
	}

	public void addToReportCasesByReportedUser(ReportCase value) {
		Objects.requireNonNull(value).changeReportedUser(this);
	}

	public void removeFromReportCasesByReportedUser(ReportCase value) {
		Objects.requireNonNull(value);
		if (value.referencesReportedUser(this))
			value.changeReportedUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkReportCasesByReportedUser(ReportCase value) {
		Objects.requireNonNull(value);
		if (!value.referencesReportedUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (reportCasesByReportedUser.stream().noneMatch(item -> sameRow(item, value, ReportCase::getId)))
			reportCasesByReportedUser.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkReportCasesByReportedUser(ReportCase value) {
		Objects.requireNonNull(value);
		if (value.referencesReportedUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (reportCasesByReportedUser.stream()
				.anyMatch(item -> sameRow(item, value, ReportCase::getId) && item.referencesReportedUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		reportCasesByReportedUser.removeIf(item -> sameRow(item, value, ReportCase::getId));
	}

	public List<ReportCase> getReportCasesByHolder() {
		return Collections.unmodifiableList(reportCasesByHolder);
	}

	public void addToReportCasesByHolder(ReportCase value) {
		Objects.requireNonNull(value).changeHolder(this);
	}

	public void removeFromReportCasesByHolder(ReportCase value) {
		Objects.requireNonNull(value);
		if (value.referencesHolder(this))
			value.changeHolder(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkReportCasesByHolder(ReportCase value) {
		Objects.requireNonNull(value);
		if (!value.referencesHolder(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (reportCasesByHolder.stream().noneMatch(item -> sameRow(item, value, ReportCase::getId)))
			reportCasesByHolder.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkReportCasesByHolder(ReportCase value) {
		Objects.requireNonNull(value);
		if (value.referencesHolder(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (reportCasesByHolder.stream()
				.anyMatch(item -> sameRow(item, value, ReportCase::getId) && item.referencesHolder(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		reportCasesByHolder.removeIf(item -> sameRow(item, value, ReportCase::getId));
	}

	public List<ReportCase> getReportCasesByConcludedBy() {
		return Collections.unmodifiableList(reportCasesByConcludedBy);
	}

	public void addToReportCasesByConcludedBy(ReportCase value) {
		Objects.requireNonNull(value).changeConcludedBy(this);
	}

	public void removeFromReportCasesByConcludedBy(ReportCase value) {
		Objects.requireNonNull(value);
		if (value.referencesConcludedBy(this))
			value.changeConcludedBy(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkReportCasesByConcludedBy(ReportCase value) {
		Objects.requireNonNull(value);
		if (!value.referencesConcludedBy(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (reportCasesByConcludedBy.stream().noneMatch(item -> sameRow(item, value, ReportCase::getId)))
			reportCasesByConcludedBy.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkReportCasesByConcludedBy(ReportCase value) {
		Objects.requireNonNull(value);
		if (value.referencesConcludedBy(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (reportCasesByConcludedBy.stream()
				.anyMatch(item -> sameRow(item, value, ReportCase::getId) && item.referencesConcludedBy(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		reportCasesByConcludedBy.removeIf(item -> sameRow(item, value, ReportCase::getId));
	}

	public List<Warning> getWarningsByWarnedUser() {
		return Collections.unmodifiableList(warningsByWarnedUser);
	}

	public void addToWarningsByWarnedUser(Warning value) {
		Objects.requireNonNull(value).changeWarnedUser(this);
	}

	public void removeFromWarningsByWarnedUser(Warning value) {
		Objects.requireNonNull(value);
		if (value.referencesWarnedUser(this))
			value.changeWarnedUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkWarningsByWarnedUser(Warning value) {
		Objects.requireNonNull(value);
		if (!value.referencesWarnedUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (warningsByWarnedUser.stream().noneMatch(item -> sameRow(item, value, Warning::getId)))
			warningsByWarnedUser.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkWarningsByWarnedUser(Warning value) {
		Objects.requireNonNull(value);
		if (value.referencesWarnedUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (warningsByWarnedUser.stream()
				.anyMatch(item -> sameRow(item, value, Warning::getId) && item.referencesWarnedUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		warningsByWarnedUser.removeIf(item -> sameRow(item, value, Warning::getId));
	}

	public List<Warning> getWarningsByIssuedBy() {
		return Collections.unmodifiableList(warningsByIssuedBy);
	}

	public void addToWarningsByIssuedBy(Warning value) {
		Objects.requireNonNull(value).changeIssuedBy(this);
	}

	public void removeFromWarningsByIssuedBy(Warning value) {
		Objects.requireNonNull(value);
		if (value.referencesIssuedBy(this))
			value.changeIssuedBy(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkWarningsByIssuedBy(Warning value) {
		Objects.requireNonNull(value);
		if (!value.referencesIssuedBy(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (warningsByIssuedBy.stream().noneMatch(item -> sameRow(item, value, Warning::getId)))
			warningsByIssuedBy.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkWarningsByIssuedBy(Warning value) {
		Objects.requireNonNull(value);
		if (value.referencesIssuedBy(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (warningsByIssuedBy.stream()
				.anyMatch(item -> sameRow(item, value, Warning::getId) && item.referencesIssuedBy(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		warningsByIssuedBy.removeIf(item -> sameRow(item, value, Warning::getId));
	}

	public void changeUserWarningStatusByUser(@Nullable UserWarningStatus value) {
		if (value != null) {
			value.changeUser(this);
		} else if (userWarningStatusByUser != null) {
			userWarningStatusByUser.changeUser(null);
		}
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkUserWarningStatusByUser(UserWarningStatus value) {
		Objects.requireNonNull(value);
		if (!value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (userWarningStatusByUser != null && !sameRow(userWarningStatusByUser, value, UserWarningStatus::getId))
			throw new IllegalStateException("Quan hệ userWarningStatusByUser đã có đối tượng khác");
		userWarningStatusByUser = value;
	}

	/** Clears an inverse reference only after its owner has moved or detached. */
	public void unlinkUserWarningStatusByUser(UserWarningStatus value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (userWarningStatusByUser != null && sameRow(userWarningStatusByUser, value, UserWarningStatus::getId)
				&& userWarningStatusByUser.referencesUser(this))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		if (sameRow(userWarningStatusByUser, value, UserWarningStatus::getId))
			userWarningStatusByUser = null;
	}

	public List<Ban> getBansByBannedUser() {
		return Collections.unmodifiableList(bansByBannedUser);
	}

	public void addToBansByBannedUser(Ban value) {
		Objects.requireNonNull(value).changeBannedUser(this);
	}

	public void removeFromBansByBannedUser(Ban value) {
		Objects.requireNonNull(value);
		if (value.referencesBannedUser(this))
			value.changeBannedUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkBansByBannedUser(Ban value) {
		Objects.requireNonNull(value);
		if (!value.referencesBannedUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (bansByBannedUser.stream().noneMatch(item -> sameRow(item, value, Ban::getId)))
			bansByBannedUser.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkBansByBannedUser(Ban value) {
		Objects.requireNonNull(value);
		if (value.referencesBannedUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (bansByBannedUser.stream()
				.anyMatch(item -> sameRow(item, value, Ban::getId) && item.referencesBannedUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		bansByBannedUser.removeIf(item -> sameRow(item, value, Ban::getId));
	}

	public List<Ban> getBansByBannedBy() {
		return Collections.unmodifiableList(bansByBannedBy);
	}

	public void addToBansByBannedBy(Ban value) {
		Objects.requireNonNull(value).changeBannedBy(this);
	}

	public void removeFromBansByBannedBy(Ban value) {
		Objects.requireNonNull(value);
		if (value.referencesBannedBy(this))
			value.changeBannedBy(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkBansByBannedBy(Ban value) {
		Objects.requireNonNull(value);
		if (!value.referencesBannedBy(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (bansByBannedBy.stream().noneMatch(item -> sameRow(item, value, Ban::getId)))
			bansByBannedBy.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkBansByBannedBy(Ban value) {
		Objects.requireNonNull(value);
		if (value.referencesBannedBy(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (bansByBannedBy.stream()
				.anyMatch(item -> sameRow(item, value, Ban::getId) && item.referencesBannedBy(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		bansByBannedBy.removeIf(item -> sameRow(item, value, Ban::getId));
	}

	public List<Appeal> getAppealsByAppellant() {
		return Collections.unmodifiableList(appealsByAppellant);
	}

	public void addToAppealsByAppellant(Appeal value) {
		Objects.requireNonNull(value).changeAppellant(this);
	}

	public void removeFromAppealsByAppellant(Appeal value) {
		Objects.requireNonNull(value);
		if (value.referencesAppellant(this))
			value.changeAppellant(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkAppealsByAppellant(Appeal value) {
		Objects.requireNonNull(value);
		if (!value.referencesAppellant(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (appealsByAppellant.stream().noneMatch(item -> sameRow(item, value, Appeal::getId)))
			appealsByAppellant.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkAppealsByAppellant(Appeal value) {
		Objects.requireNonNull(value);
		if (value.referencesAppellant(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (appealsByAppellant.stream()
				.anyMatch(item -> sameRow(item, value, Appeal::getId) && item.referencesAppellant(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		appealsByAppellant.removeIf(item -> sameRow(item, value, Appeal::getId));
	}

	public List<Appeal> getAppealsByHolder() {
		return Collections.unmodifiableList(appealsByHolder);
	}

	public void addToAppealsByHolder(Appeal value) {
		Objects.requireNonNull(value).changeHolder(this);
	}

	public void removeFromAppealsByHolder(Appeal value) {
		Objects.requireNonNull(value);
		if (value.referencesHolder(this))
			value.changeHolder(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkAppealsByHolder(Appeal value) {
		Objects.requireNonNull(value);
		if (!value.referencesHolder(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (appealsByHolder.stream().noneMatch(item -> sameRow(item, value, Appeal::getId)))
			appealsByHolder.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkAppealsByHolder(Appeal value) {
		Objects.requireNonNull(value);
		if (value.referencesHolder(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (appealsByHolder.stream()
				.anyMatch(item -> sameRow(item, value, Appeal::getId) && item.referencesHolder(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		appealsByHolder.removeIf(item -> sameRow(item, value, Appeal::getId));
	}

	public List<Appeal> getAppealsByConcludedBy() {
		return Collections.unmodifiableList(appealsByConcludedBy);
	}

	public void addToAppealsByConcludedBy(Appeal value) {
		Objects.requireNonNull(value).changeConcludedBy(this);
	}

	public void removeFromAppealsByConcludedBy(Appeal value) {
		Objects.requireNonNull(value);
		if (value.referencesConcludedBy(this))
			value.changeConcludedBy(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkAppealsByConcludedBy(Appeal value) {
		Objects.requireNonNull(value);
		if (!value.referencesConcludedBy(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (appealsByConcludedBy.stream().noneMatch(item -> sameRow(item, value, Appeal::getId)))
			appealsByConcludedBy.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkAppealsByConcludedBy(Appeal value) {
		Objects.requireNonNull(value);
		if (value.referencesConcludedBy(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (appealsByConcludedBy.stream()
				.anyMatch(item -> sameRow(item, value, Appeal::getId) && item.referencesConcludedBy(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		appealsByConcludedBy.removeIf(item -> sameRow(item, value, Appeal::getId));
	}

	public List<Proposal> getProposalsBySender() {
		return Collections.unmodifiableList(proposalsBySender);
	}

	public void addToProposalsBySender(Proposal value) {
		Objects.requireNonNull(value).changeSender(this);
	}

	public void removeFromProposalsBySender(Proposal value) {
		Objects.requireNonNull(value);
		if (value.referencesSender(this))
			value.changeSender(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkProposalsBySender(Proposal value) {
		Objects.requireNonNull(value);
		if (!value.referencesSender(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (proposalsBySender.stream().noneMatch(item -> sameRow(item, value, Proposal::getId)))
			proposalsBySender.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkProposalsBySender(Proposal value) {
		Objects.requireNonNull(value);
		if (value.referencesSender(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (proposalsBySender.stream()
				.anyMatch(item -> sameRow(item, value, Proposal::getId) && item.referencesSender(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		proposalsBySender.removeIf(item -> sameRow(item, value, Proposal::getId));
	}

	public List<Proposal> getProposalsByNominee() {
		return Collections.unmodifiableList(proposalsByNominee);
	}

	public void addToProposalsByNominee(Proposal value) {
		Objects.requireNonNull(value).changeNominee(this);
	}

	public void removeFromProposalsByNominee(Proposal value) {
		Objects.requireNonNull(value);
		if (value.referencesNominee(this))
			value.changeNominee(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkProposalsByNominee(Proposal value) {
		Objects.requireNonNull(value);
		if (!value.referencesNominee(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (proposalsByNominee.stream().noneMatch(item -> sameRow(item, value, Proposal::getId)))
			proposalsByNominee.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkProposalsByNominee(Proposal value) {
		Objects.requireNonNull(value);
		if (value.referencesNominee(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (proposalsByNominee.stream()
				.anyMatch(item -> sameRow(item, value, Proposal::getId) && item.referencesNominee(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		proposalsByNominee.removeIf(item -> sameRow(item, value, Proposal::getId));
	}

	public List<BannerDismissal> getBannerDismissalsByUser() {
		return Collections.unmodifiableList(bannerDismissalsByUser);
	}

	public void addToBannerDismissalsByUser(BannerDismissal value) {
		Objects.requireNonNull(value).changeUser(this);
	}

	public void removeFromBannerDismissalsByUser(BannerDismissal value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			value.changeUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkBannerDismissalsByUser(BannerDismissal value) {
		Objects.requireNonNull(value);
		if (!value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (bannerDismissalsByUser.stream().noneMatch(item -> sameRow(item, value, BannerDismissal::getId)))
			bannerDismissalsByUser.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkBannerDismissalsByUser(BannerDismissal value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (bannerDismissalsByUser.stream()
				.anyMatch(item -> sameRow(item, value, BannerDismissal::getId) && item.referencesUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		bannerDismissalsByUser.removeIf(item -> sameRow(item, value, BannerDismissal::getId));
	}

	public List<Group> getGroupsByCreator() {
		return Collections.unmodifiableList(groupsByCreator);
	}

	public void addToGroupsByCreator(Group value) {
		Objects.requireNonNull(value).changeCreator(this);
	}

	public void removeFromGroupsByCreator(Group value) {
		Objects.requireNonNull(value);
		if (value.referencesCreator(this))
			value.changeCreator(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkGroupsByCreator(Group value) {
		Objects.requireNonNull(value);
		if (!value.referencesCreator(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (groupsByCreator.stream().noneMatch(item -> sameRow(item, value, Group::getId)))
			groupsByCreator.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkGroupsByCreator(Group value) {
		Objects.requireNonNull(value);
		if (value.referencesCreator(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (groupsByCreator.stream()
				.anyMatch(item -> sameRow(item, value, Group::getId) && item.referencesCreator(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		groupsByCreator.removeIf(item -> sameRow(item, value, Group::getId));
	}

	public List<GroupMember> getGroupMembersByUser() {
		return Collections.unmodifiableList(groupMembersByUser);
	}

	public void addToGroupMembersByUser(GroupMember value) {
		Objects.requireNonNull(value).changeUser(this);
	}

	public void removeFromGroupMembersByUser(GroupMember value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			value.changeUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkGroupMembersByUser(GroupMember value) {
		Objects.requireNonNull(value);
		if (!value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (groupMembersByUser.stream().noneMatch(item -> sameRow(item, value, GroupMember::getId)))
			groupMembersByUser.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkGroupMembersByUser(GroupMember value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (groupMembersByUser.stream()
				.anyMatch(item -> sameRow(item, value, GroupMember::getId) && item.referencesUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		groupMembersByUser.removeIf(item -> sameRow(item, value, GroupMember::getId));
	}

	public List<GroupJoinBlock> getGroupJoinBlocksByBlockedUser() {
		return Collections.unmodifiableList(groupJoinBlocksByBlockedUser);
	}

	public void addToGroupJoinBlocksByBlockedUser(GroupJoinBlock value) {
		Objects.requireNonNull(value).changeBlockedUser(this);
	}

	public void removeFromGroupJoinBlocksByBlockedUser(GroupJoinBlock value) {
		Objects.requireNonNull(value);
		if (value.referencesBlockedUser(this))
			value.changeBlockedUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkGroupJoinBlocksByBlockedUser(GroupJoinBlock value) {
		Objects.requireNonNull(value);
		if (!value.referencesBlockedUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (groupJoinBlocksByBlockedUser.stream().noneMatch(item -> sameRow(item, value, GroupJoinBlock::getId)))
			groupJoinBlocksByBlockedUser.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkGroupJoinBlocksByBlockedUser(GroupJoinBlock value) {
		Objects.requireNonNull(value);
		if (value.referencesBlockedUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (groupJoinBlocksByBlockedUser.stream()
				.anyMatch(item -> sameRow(item, value, GroupJoinBlock::getId) && item.referencesBlockedUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		groupJoinBlocksByBlockedUser.removeIf(item -> sameRow(item, value, GroupJoinBlock::getId));
	}

	public List<GroupJoinRequest> getGroupJoinRequestsByRequester() {
		return Collections.unmodifiableList(groupJoinRequestsByRequester);
	}

	public void addToGroupJoinRequestsByRequester(GroupJoinRequest value) {
		Objects.requireNonNull(value).changeRequester(this);
	}

	public void removeFromGroupJoinRequestsByRequester(GroupJoinRequest value) {
		Objects.requireNonNull(value);
		if (value.referencesRequester(this))
			value.changeRequester(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkGroupJoinRequestsByRequester(GroupJoinRequest value) {
		Objects.requireNonNull(value);
		if (!value.referencesRequester(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (groupJoinRequestsByRequester.stream().noneMatch(item -> sameRow(item, value, GroupJoinRequest::getId)))
			groupJoinRequestsByRequester.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkGroupJoinRequestsByRequester(GroupJoinRequest value) {
		Objects.requireNonNull(value);
		if (value.referencesRequester(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (groupJoinRequestsByRequester.stream()
				.anyMatch(item -> sameRow(item, value, GroupJoinRequest::getId) && item.referencesRequester(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		groupJoinRequestsByRequester.removeIf(item -> sameRow(item, value, GroupJoinRequest::getId));
	}

	public List<Upvote> getUpvotesByUpvoter() {
		return Collections.unmodifiableList(upvotesByUpvoter);
	}

	public void addToUpvotesByUpvoter(Upvote value) {
		Objects.requireNonNull(value).changeUpvoter(this);
	}

	public void removeFromUpvotesByUpvoter(Upvote value) {
		Objects.requireNonNull(value);
		if (value.referencesUpvoter(this))
			value.changeUpvoter(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkUpvotesByUpvoter(Upvote value) {
		Objects.requireNonNull(value);
		if (!value.referencesUpvoter(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (upvotesByUpvoter.stream().noneMatch(item -> sameRow(item, value, Upvote::getId)))
			upvotesByUpvoter.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkUpvotesByUpvoter(Upvote value) {
		Objects.requireNonNull(value);
		if (value.referencesUpvoter(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (upvotesByUpvoter.stream()
				.anyMatch(item -> sameRow(item, value, Upvote::getId) && item.referencesUpvoter(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		upvotesByUpvoter.removeIf(item -> sameRow(item, value, Upvote::getId));
	}

	public List<EarnedBadge> getEarnedBadges() {
		return Collections.unmodifiableList(earnedBadges);
	}

	public void addToEarnedBadges(EarnedBadge value) {
		Objects.requireNonNull(value).changeUser(this);
	}

	public void removeFromEarnedBadges(EarnedBadge value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			value.changeUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkEarnedBadges(EarnedBadge value) {
		Objects.requireNonNull(value);
		if (!value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (earnedBadges.stream().noneMatch(item -> sameRow(item, value, EarnedBadge::getId)))
			earnedBadges.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkEarnedBadges(EarnedBadge value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (earnedBadges.stream()
				.anyMatch(item -> sameRow(item, value, EarnedBadge::getId) && item.referencesUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		earnedBadges.removeIf(item -> sameRow(item, value, EarnedBadge::getId));
	}

	public List<EarnedTitle> getEarnedTitlesByUser() {
		return Collections.unmodifiableList(earnedTitlesByUser);
	}

	public void addToEarnedTitlesByUser(EarnedTitle value) {
		Objects.requireNonNull(value).changeUser(this);
	}

	public void removeFromEarnedTitlesByUser(EarnedTitle value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			value.changeUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkEarnedTitlesByUser(EarnedTitle value) {
		Objects.requireNonNull(value);
		if (!value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (earnedTitlesByUser.stream().noneMatch(item -> sameRow(item, value, EarnedTitle::getId)))
			earnedTitlesByUser.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkEarnedTitlesByUser(EarnedTitle value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (earnedTitlesByUser.stream()
				.anyMatch(item -> sameRow(item, value, EarnedTitle::getId) && item.referencesUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		earnedTitlesByUser.removeIf(item -> sameRow(item, value, EarnedTitle::getId));
	}

	public List<LeaderboardEntry> getLeaderboardEntriesByUser() {
		return Collections.unmodifiableList(leaderboardEntriesByUser);
	}

	public void addToLeaderboardEntriesByUser(LeaderboardEntry value) {
		Objects.requireNonNull(value).changeUser(this);
	}

	public void removeFromLeaderboardEntriesByUser(LeaderboardEntry value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			value.changeUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkLeaderboardEntriesByUser(LeaderboardEntry value) {
		Objects.requireNonNull(value);
		if (!value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (leaderboardEntriesByUser.stream().noneMatch(item -> sameRow(item, value, LeaderboardEntry::getId)))
			leaderboardEntriesByUser.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkLeaderboardEntriesByUser(LeaderboardEntry value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (leaderboardEntriesByUser.stream()
				.anyMatch(item -> sameRow(item, value, LeaderboardEntry::getId) && item.referencesUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		leaderboardEntriesByUser.removeIf(item -> sameRow(item, value, LeaderboardEntry::getId));
	}

	public List<ConversationMember> getConversationMembersByUser() {
		return Collections.unmodifiableList(conversationMembersByUser);
	}

	public void addToConversationMembersByUser(ConversationMember value) {
		Objects.requireNonNull(value).changeUser(this);
	}

	public void removeFromConversationMembersByUser(ConversationMember value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			value.changeUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkConversationMembersByUser(ConversationMember value) {
		Objects.requireNonNull(value);
		if (!value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (conversationMembersByUser.stream().noneMatch(item -> sameRow(item, value, ConversationMember::getId)))
			conversationMembersByUser.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkConversationMembersByUser(ConversationMember value) {
		Objects.requireNonNull(value);
		if (value.referencesUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (conversationMembersByUser.stream()
				.anyMatch(item -> sameRow(item, value, ConversationMember::getId) && item.referencesUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		conversationMembersByUser.removeIf(item -> sameRow(item, value, ConversationMember::getId));
	}

	public List<Message> getMessagesBySender() {
		return Collections.unmodifiableList(messagesBySender);
	}

	public void addToMessagesBySender(Message value) {
		Objects.requireNonNull(value).changeSender(this);
	}

	public void removeFromMessagesBySender(Message value) {
		Objects.requireNonNull(value);
		if (value.referencesSender(this))
			value.changeSender(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkMessagesBySender(Message value) {
		Objects.requireNonNull(value);
		if (!value.referencesSender(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (messagesBySender.stream().noneMatch(item -> sameRow(item, value, Message::getId)))
			messagesBySender.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkMessagesBySender(Message value) {
		Objects.requireNonNull(value);
		if (value.referencesSender(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (messagesBySender.stream()
				.anyMatch(item -> sameRow(item, value, Message::getId) && item.referencesSender(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		messagesBySender.removeIf(item -> sameRow(item, value, Message::getId));
	}

	public List<ChatMemberProposal> getChatMemberProposalsByProposedUser() {
		return Collections.unmodifiableList(chatMemberProposalsByProposedUser);
	}

	public void addToChatMemberProposalsByProposedUser(ChatMemberProposal value) {
		Objects.requireNonNull(value).changeProposedUser(this);
	}

	public void removeFromChatMemberProposalsByProposedUser(ChatMemberProposal value) {
		Objects.requireNonNull(value);
		if (value.referencesProposedUser(this))
			value.changeProposedUser(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkChatMemberProposalsByProposedUser(ChatMemberProposal value) {
		Objects.requireNonNull(value);
		if (!value.referencesProposedUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (chatMemberProposalsByProposedUser.stream()
				.noneMatch(item -> sameRow(item, value, ChatMemberProposal::getId)))
			chatMemberProposalsByProposedUser.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkChatMemberProposalsByProposedUser(ChatMemberProposal value) {
		Objects.requireNonNull(value);
		if (value.referencesProposedUser(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (chatMemberProposalsByProposedUser.stream().anyMatch(
				item -> sameRow(item, value, ChatMemberProposal::getId) && item.referencesProposedUser(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		chatMemberProposalsByProposedUser.removeIf(item -> sameRow(item, value, ChatMemberProposal::getId));
	}

	public List<ChatMemberProposal> getChatMemberProposalsByProposer() {
		return Collections.unmodifiableList(chatMemberProposalsByProposer);
	}

	public void addToChatMemberProposalsByProposer(ChatMemberProposal value) {
		Objects.requireNonNull(value).changeProposer(this);
	}

	public void removeFromChatMemberProposalsByProposer(ChatMemberProposal value) {
		Objects.requireNonNull(value);
		if (value.referencesProposer(this))
			value.changeProposer(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkChatMemberProposalsByProposer(ChatMemberProposal value) {
		Objects.requireNonNull(value);
		if (!value.referencesProposer(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (chatMemberProposalsByProposer.stream().noneMatch(item -> sameRow(item, value, ChatMemberProposal::getId)))
			chatMemberProposalsByProposer.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkChatMemberProposalsByProposer(ChatMemberProposal value) {
		Objects.requireNonNull(value);
		if (value.referencesProposer(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (chatMemberProposalsByProposer.stream()
				.anyMatch(item -> sameRow(item, value, ChatMemberProposal::getId) && item.referencesProposer(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		chatMemberProposalsByProposer.removeIf(item -> sameRow(item, value, ChatMemberProposal::getId));
	}

	public List<ChatJoinRequest> getChatJoinRequestsByRequester() {
		return Collections.unmodifiableList(chatJoinRequestsByRequester);
	}

	public void addToChatJoinRequestsByRequester(ChatJoinRequest value) {
		Objects.requireNonNull(value).changeRequester(this);
	}

	public void removeFromChatJoinRequestsByRequester(ChatJoinRequest value) {
		Objects.requireNonNull(value);
		if (value.referencesRequester(this))
			value.changeRequester(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkChatJoinRequestsByRequester(ChatJoinRequest value) {
		Objects.requireNonNull(value);
		if (!value.referencesRequester(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (chatJoinRequestsByRequester.stream().noneMatch(item -> sameRow(item, value, ChatJoinRequest::getId)))
			chatJoinRequestsByRequester.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkChatJoinRequestsByRequester(ChatJoinRequest value) {
		Objects.requireNonNull(value);
		if (value.referencesRequester(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (chatJoinRequestsByRequester.stream()
				.anyMatch(item -> sameRow(item, value, ChatJoinRequest::getId) && item.referencesRequester(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		chatJoinRequestsByRequester.removeIf(item -> sameRow(item, value, ChatJoinRequest::getId));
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
 public void replacePasswordHash(String encoded) {
  if(password==null) throw new IllegalStateException("Tài khoản chưa có mật khẩu");
  password=java.util.Objects.requireNonNull(encoded);
 }

 public void reactivate(){
  if(status!=AccountStatus.DEACTIVATED || deactivatedAt==null) throw new IllegalStateException("Tài khoản không thể kích hoạt lại");
  status=AccountStatus.ACTIVE;deactivatedAt=null;deletionWarningQueuedFor=null;
 }
 public void forgetDeletedReactivationCodes(java.util.Collection<Long> ids){
  if(jakarta.persistence.Persistence.getPersistenceUtil().isLoaded(this,"reactivationCodes")) reactivationCodes.removeIf(row->ids.contains(row.getId()));
 }

 public void renameProfile(String username,String displayName){this.username=java.util.Objects.requireNonNull(username);this.displayName=java.util.Objects.requireNonNull(displayName);}

 /** Moderation (FR-M08-14.03): only an ACTIVE account is banned; Administration keeps the deadline in sync. */
 public void ban(){if(status!=AccountStatus.ACTIVE)throw new IllegalStateException("Chỉ tài khoản đang hoạt động mới bị ban");status=AccountStatus.BANNED;}
 /** Ban lifted or expired (FR-M08-15.01, FR-M08-14.08). */
 public void unban(){if(status!=AccountStatus.BANNED)throw new IllegalStateException("Tài khoản không bị ban");status=AccountStatus.ACTIVE;}
 /** A banned Moderator loses the role (FR-M08-14.05). */
 public void changeRole(UserRole value){role=java.util.Objects.requireNonNull(value);}

 public void deactivate(java.time.Instant now){if(status!=AccountStatus.ACTIVE && status!=AccountStatus.BANNED)throw new IllegalStateException("Tài khoản không thể vô hiệu hóa");status=AccountStatus.DEACTIVATED;deactivatedAt=java.util.Objects.requireNonNull(now);deletionWarningQueuedFor=null;}

 @Column(name="deletion_warning_queued_for",columnDefinition="timestamptz") private @Nullable Instant deletionWarningQueuedFor;
 public void markDeletionWarningQueuedFor(java.time.Instant cycle){if(status!=AccountStatus.DEACTIVATED || !java.util.Objects.equals(deactivatedAt,cycle))throw new IllegalStateException("Chu kỳ vô hiệu hóa đã thay đổi");deletionWarningQueuedFor=cycle;}

 public void erasePersonalData(){
  if(status!=AccountStatus.DEACTIVATED)throw new IllegalStateException("Tài khoản không đủ điều kiện xóa");
  email=null;password=null;googleLink=null;displayName=null;profile=null;deletionWarningQueuedFor=null;status=AccountStatus.DELETED;
  if(jakarta.persistence.Persistence.getPersistenceUtil().isLoaded(this,"magicLinks"))magicLinks.clear();
  if(jakarta.persistence.Persistence.getPersistenceUtil().isLoaded(this,"reactivationCodes"))reactivationCodes.clear();
  if(jakarta.persistence.Persistence.getPersistenceUtil().isLoaded(this,"policyConsents"))policyConsents.clear();
 }

}
