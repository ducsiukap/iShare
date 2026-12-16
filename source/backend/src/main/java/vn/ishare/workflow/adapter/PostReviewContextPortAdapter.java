package vn.ishare.workflow.adapter;

import java.util.Locale;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.administration.entity.ReportCase;
import vn.ishare.administration.repository.report.ReportCaseRepository;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;
import vn.ishare.post.repository.CommentRepository;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.spi.PostReviewContextPort;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.UserRole;
import vn.ishare.user.repository.UserRepository;

@Component
@Primary
public class PostReviewContextPortAdapter implements PostReviewContextPort {

	private final UserRepository userRepo;
	private final ReportCaseRepository reportCaseRepo;
	private final PostRepository postRepo;
	private final CommentRepository commentRepo;

	public PostReviewContextPortAdapter(
		UserRepository userRepo,
		ReportCaseRepository reportCaseRepo,
		PostRepository postRepo,
		CommentRepository commentRepo) {
		this.userRepo = userRepo;
		this.reportCaseRepo = reportCaseRepo;
		this.postRepo = postRepo;
		this.commentRepo = commentRepo;
	}

	@Override
	@Transactional(readOnly = true)
	public OptionalGrant authorizePostReview(long actorId, String contextType, long contextId, long postId) {
		if (contextId <= 0 || contextType == null || contextType.isBlank()) {
			return OptionalGrant.denied();
		}
		User actor = userRepo.findById(actorId).orElse(null);
		if (actor == null) {
			return OptionalGrant.denied();
		}
		boolean isStaff = actor.getRole() == UserRole.MODERATOR || actor.getRole() == UserRole.ADMIN;
		String normalized = contextType.trim().toUpperCase(Locale.ROOT);

		if ("REPORT".equals(normalized) || "REPORT_CASE".equals(normalized)) {
			ReportCase rc = reportCaseRepo.findById(contextId).orElse(null);
			if (rc == null || rc.getPost() == null || rc.getPost().getId() == null || rc.getPost().getId() != postId) {
				return OptionalGrant.denied();
			}
			if (isStaff) {
				User subject = rc.getReportedUser() != null ? rc.getReportedUser() : rc.getPost().getAuthor();
				return staffReportGrant(actor, subject);
			}
			boolean isReportedAuthor = rc.getReportedUser() != null
				&& rc.getReportedUser().getId() != null
				&& rc.getReportedUser().getId() == actorId;
			return isReportedAuthor ? new OptionalGrant(true, false) : OptionalGrant.denied();
		}

		if ("MODERATION".equals(normalized) || "APPEAL".equals(normalized)) {
			Post post = postRepo.findById(postId).orElse(null);
			if (post == null) {
				return OptionalGrant.denied();
			}
			if (isStaff) {
				return new OptionalGrant(true, true);
			}
			boolean isAuthor = post.getAuthor() != null
				&& post.getAuthor().getId() != null
				&& post.getAuthor().getId() == actorId;
			return isAuthor ? new OptionalGrant(true, false) : OptionalGrant.denied();
		}

		return OptionalGrant.denied();
	}

	@Override
	@Transactional(readOnly = true)
	public OptionalGrant authorizeCommentReview(long actorId, String contextType, long contextId, long commentId) {
		if (contextId <= 0 || contextType == null || contextType.isBlank()) {
			return OptionalGrant.denied();
		}
		User actor = userRepo.findById(actorId).orElse(null);
		if (actor == null) {
			return OptionalGrant.denied();
		}
		boolean isStaff = actor.getRole() == UserRole.MODERATOR || actor.getRole() == UserRole.ADMIN;
		String normalized = contextType.trim().toUpperCase(Locale.ROOT);

		if ("OWN_HIDDEN_COMMENT".equals(normalized)) {
			Comment comment = commentRepo.findById(commentId).orElse(null);
			boolean own = contextId == commentId && comment != null && comment.getAuthor() != null
				&& comment.getScannedAt() != null && comment.getModState() == vn.ishare.post.enums.CommentModState.HIDDEN
				&& java.util.Objects.equals(comment.getAuthor().getId(), actorId);
			return own ? new OptionalGrant(true, false) : OptionalGrant.denied();
		}

		if ("REPORT".equals(normalized) || "REPORT_CASE".equals(normalized)) {
			ReportCase rc = reportCaseRepo.findById(contextId).orElse(null);
			if (rc == null || rc.getComment() == null || rc.getComment().getId() == null || rc.getComment().getId() != commentId) {
				return OptionalGrant.denied();
			}
			if (isStaff) {
				User subject = rc.getReportedUser() != null ? rc.getReportedUser() : rc.getComment().getAuthor();
				return staffReportGrant(actor, subject);
			}
			boolean isReportedAuthor = rc.getReportedUser() != null
				&& rc.getReportedUser().getId() != null
				&& rc.getReportedUser().getId() == actorId;
			return isReportedAuthor ? new OptionalGrant(true, false) : OptionalGrant.denied();
		}

		if ("MODERATION".equals(normalized) || "APPEAL".equals(normalized)) {
			Comment comment = commentRepo.findById(commentId).orElse(null);
			if (comment == null) {
				return OptionalGrant.denied();
			}
			if (isStaff) {
				return new OptionalGrant(true, true);
			}
			boolean isAuthor = comment.getAuthor() != null
				&& comment.getAuthor().getId() != null
				&& comment.getAuthor().getId() == actorId;
			return isAuthor ? new OptionalGrant(true, false) : OptionalGrant.denied();
		}

		return OptionalGrant.denied();
	}

	private OptionalGrant staffReportGrant(User actor, User subject) {
		if (subject != null && (java.util.Objects.equals(actor.getId(), subject.getId())
			|| subject.getRole() == UserRole.ADMIN
			|| subject.getRole() == UserRole.MODERATOR && actor.getRole() != UserRole.ADMIN)) {
			return OptionalGrant.denied();
		}
		return new OptionalGrant(true, true);
	}
}
