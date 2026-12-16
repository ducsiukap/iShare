package vn.ishare.notification.mapper;

import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.notification.dto.response.NotificationPageView;
import vn.ishare.notification.dto.response.NotificationView;
import vn.ishare.notification.dto.response.ProposalPresentationView;
import vn.ishare.notification.dto.response.PublicActorView;
import vn.ishare.notification.entity.Notification;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.notification.spi.NotificationOwnerContextPort;
import vn.ishare.notification.spi.NotificationProposalPort;
import vn.ishare.notification.spi.NotificationUserPort;

/** Maps Notification entities and owner projections to safe client NotificationPageView DTOs. */
@Component
public class NoticeMapper {

	public NotificationPageView page(
		List<Notification> rows,
		Map<Long, NotificationUserPort.PublicActor> actors,
		Map<Long, Long> upvoterCounts,
		Map<NotificationOwnerContextPort.ContextRef, NotificationOwnerContextPort.NoticeContext> contexts,
		Map<Long, NotificationProposalPort.ProposalStateView> proposals,
		@Nullable String nextCursor,
		long unreadCount) {
		List<NotificationView> items = rows.stream()
			.map(row -> toView(row, actors, upvoterCounts, contexts, proposals))
			.toList();
		return new NotificationPageView(items, nextCursor, unreadCount);
	}

	private NotificationView toView(
		Notification row,
		Map<Long, NotificationUserPort.PublicActor> actors,
		Map<Long, Long> upvoterCounts,
		Map<NotificationOwnerContextPort.ContextRef, NotificationOwnerContextPort.NoticeContext> contexts,
		Map<Long, NotificationProposalPort.ProposalStateView> proposals) {
		Long actorId = row.getActor() != null ? row.getActor().getId() : null;
		NotificationUserPort.PublicActor actor = actorId != null ? actors.get(actorId) : null;
		PublicActorView actorView = actor == null ? null : new PublicActorView(
			actor.userId(), actor.displayName(), actor.avatarUrl(), actor.deleted(), actor.deactivated()
		);
		String actorName = actor != null ? actor.displayName() : "Ai đó";

		long count = upvoterCounts.getOrDefault(row.getId(), 1L);
		long others = Math.max(0L, count - 1L);

		ProposalPresentationView proposalView = null;
		if (row.getProposal() != null && row.getProposal().getId() != null) {
			NotificationProposalPort.ProposalStateView state = proposals.get(row.getProposal().getId());
			if (state != null) {
				proposalView = new ProposalPresentationView(
					state.proposalId(),
					state.state().name().toLowerCase(),
					state.choice(),
					state.canRespond()
				);
			}
		}

		boolean canAppeal = row.getAppealLink() != null && !row.getAppealLink().isBlank();
		String text = buildText(row.getEventType(), actorName, others);
		if (row.getWarning() != null && (row.getEventType() == NotificationEventType.POST_REJECTED
			|| row.getEventType() == NotificationEventType.COMMENT_HIDDEN)) {
			text += " Bạn đã nhận một cảnh cáo từ hệ thống kiểm duyệt.";
		}
		String targetKind = resolveTargetKind(row);

		return new NotificationView(
			row.getId() != null ? row.getId() : 0L,
			row.getEventType(),
			row.isRead(),
			row.getOccurredAt(),
			row.getLastUpdatedAt(),
			actorView,
			text,
			proposalView,
			canAppeal,
			targetKind
		);
	}

	private static String buildText(NotificationEventType type, String actorName, long others) {
		return switch (type) {
			case PASSWORD_CHANGED -> "Mật khẩu tài khoản của bạn đã được thay đổi.";
			case GOOGLE_LINKED -> "Tài khoản Google đã được liên kết với iShare.";
			case NEW_FOLLOWER -> actorName + " đã bắt đầu theo dõi bạn.";
			case FOLLOWED_USER_NEW_POST -> actorName + " vừa đăng một bài viết mới.";
			case POST_PUBLISHED -> "Bài viết của bạn đã được đăng công khai.";
			case POST_REJECTED -> "Bài viết của bạn đã bị từ chối đăng.";
			case POST_HIDDEN -> "Bài viết của bạn đã bị ẩn bởi kiểm duyệt.";
			case POLL_ENDED -> "Cuộc bình chọn trong bài viết của bạn đã kết thúc.";
			case POST_UPVOTED -> others > 0
				? actorName + " và " + others + " người khác đã upvote bài viết của bạn."
				: actorName + " đã upvote bài viết của bạn.";
			case COMMENT_UPVOTED -> others > 0
				? actorName + " và " + others + " người khác đã upvote bình luận của bạn."
				: actorName + " đã upvote bình luận của bạn.";
			case NEW_COMMENT -> actorName + " đã bình luận về bài viết của bạn.";
			case REPLY -> actorName + " đã trả lời bình luận của bạn.";
			case MENTION -> actorName + " đã nhắc đến bạn.";
			case COMMENT_HIDDEN -> "Bình luận của bạn đã bị ẩn bởi kiểm duyệt.";
			case REPORT_RESULT -> "Báo cáo vi phạm của bạn đã có kết quả xử lý.";
			case WARNING_ISSUED -> "Bạn đã nhận một cảnh cáo từ hệ thống kiểm duyệt.";
			case BANNED -> "Tài khoản của bạn đã bị khóa.";
			case UNBANNED -> "Tài khoản của bạn đã được mở khóa.";
			case BAN_APPEAL_CONCLUDED -> "Khiếu nại khóa tài khoản của bạn đã được kết luận.";
			case POST_APPEAL_CONCLUDED -> "Khiếu nại bài viết của bạn đã được kết luận.";
			case WARNING_APPEAL_CONCLUDED -> "Khiếu nại cảnh cáo của bạn đã được kết luận.";
			case GROUP_INVITED -> actorName + " đã mời bạn tham gia một nhóm.";
			case GROUP_JOIN_REQUESTED -> actorName + " đã gửi yêu cầu tham gia nhóm.";
			case GROUP_JOIN_APPROVED -> "Yêu cầu tham gia nhóm của bạn đã được chấp nhận.";
			case GROUP_MOD_APPOINTED -> "Bạn đã được bổ nhiệm làm điều hành viên nhóm.";
			case GROUP_KICKED -> "Bạn đã bị xóa khỏi nhóm.";
			case GROUP_OWNER_TRANSFERRED -> "Bạn đã trở thành chủ sở hữu mới của nhóm.";
			case GROUP_CONTENT_REMOVED -> "Nội dung của bạn trong nhóm đã bị gỡ.";
			case BADGE_EARNED -> "Bạn vừa đạt được một huy hiệu mới.";
			case WEEKLY_STAR_EARNED -> "Chúc mừng! Bạn đã đạt danh hiệu Ngôi sao tuần.";
			case MOD_PROPOSAL -> "Bạn nhận được lời mời làm Điều hành viên (Moderator).";
			case ADMIN_PROPOSAL -> "Bạn nhận được lời mời làm Quản trị viên (Admin).";
		};
	}

	private static String resolveTargetKind(Notification row) {
		if (row.getComment() != null) return "COMMENT";
		if (row.getPost() != null) return "POST";
		if (row.getGroup() != null) return "GROUP";
		if (row.getProposal() != null) return "PROPOSAL";
		if (row.getAppeal() != null) return "APPEAL";
		if (row.getWarning() != null) return "WARNING";
		if (row.getBan() != null) return "BAN";
		if (row.getReport() != null) return "REPORT";
		if (row.getBadge() != null || row.getEarnedTitle() != null) return "REWARD";
		return "ACCOUNT";
	}
}
