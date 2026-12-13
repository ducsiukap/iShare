package vn.ishare.notification.spi.defaults;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.notification.enums.EmailEventType;
import vn.ishare.notification.spi.NotificationChatPort;
import vn.ishare.notification.spi.NotificationInteractionPort;
import vn.ishare.notification.spi.NotificationOwnerContextPort;
import vn.ishare.notification.spi.NotificationPostPort;
import vn.ishare.notification.spi.NotificationProposalPort;
import vn.ishare.notification.spi.NotificationUserPort;
import vn.ishare.user.entity.User;

/**
 * Safe fallback SPI beans when neighboring modules (chat, interaction, administration, group)
 * have not yet wired their @Primary workflow adapters.
 */
@Configuration
public class NotificationDefaultSpiConfiguration {

	@Bean
	@ConditionalOnMissingBean(NotificationChatPort.class)
	public NotificationChatPort defaultNotificationChatPort() {
		return new NotificationChatPort() {
			@Override
			public long unreadConversationCount(long userId) {
				return 0L;
			}

			@Override
			public ConversationReference requireCurrentMemberForPreference(
				@Nullable CurrentUser actor,
				long conversationId) {
				throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Chưa có quyền truy cập cuộc trò chuyện");
			}

			@Override
			public Optional<ChatDeliveryContext> popupContext(long messageId, long recipientId) {
				return Optional.empty();
			}
		};
	}

	@Bean
	@ConditionalOnMissingBean(NotificationInteractionPort.class)
	public NotificationInteractionPort defaultNotificationInteractionPort() {
		return (authorId, afterFollowerId, limit) -> new NotificationInteractionPort.FollowerPage(List.of(), null);
	}

	@Bean
	@ConditionalOnMissingBean(NotificationProposalPort.class)
	public NotificationProposalPort defaultNotificationProposalPort() {
		return (recipientId, proposalIds) -> Map.of();
	}

	@Bean
	@ConditionalOnMissingBean(NotificationOwnerContextPort.class)
	public NotificationOwnerContextPort defaultNotificationOwnerContextPort() {
		return new NotificationOwnerContextPort() {
			@Override
			public Map<ContextRef, NoticeContext> noticeLabelsAndActions(long viewerId, Set<ContextRef> refs) {
				return Map.of();
			}

			@Override
			public Optional<NotificationPostPort.ResolvedTarget> resolveNonPostTarget(
				@Nullable CurrentUser actor,
				ContextRef ref) {
				return Optional.empty();
			}
		};
	}

	@Bean
	@ConditionalOnMissingBean(NotificationUserPort.class)
	public NotificationUserPort defaultNotificationUserPort() {
		return new NotificationUserPort() {
			@Override
			public ActorContext requireNotificationReader(@Nullable CurrentUser principal) {
				throw BusinessException.notImplemented("NotificationUserPort chưa được nối");
			}

			@Override
			public ActorContext requireAuthenticated(@Nullable CurrentUser principal) {
				throw BusinessException.notImplemented("NotificationUserPort chưa được nối");
			}

			@Override
			public User lockActorReference(@Nullable CurrentUser principal) {
				throw BusinessException.notImplemented("NotificationUserPort chưa được nối");
			}

			@Override
			public Optional<RecipientDeliveryContext> deliveryContext(long userId) {
				return Optional.empty();
			}

			@Override
			public Map<Long, PublicActor> publicActors(Set<Long> actorIds, @Nullable CurrentUser viewer) {
				return Map.of();
			}

			@Override
			public Optional<String> deliveryRecipient(
				long userId,
				EmailEventType emailEventType,
				@Nullable Instant lifecycleCycle) {
				return Optional.empty();
			}
		};
	}

	@Bean
	@ConditionalOnMissingBean(NotificationPostPort.class)
	public NotificationPostPort defaultNotificationPostPort() {
		return new NotificationPostPort() {
			@Override
			public PostReference requirePreferenceAccess(@Nullable CurrentUser actor, long postId) {
				throw BusinessException.notImplemented("NotificationPostPort chưa được nối");
			}

			@Override
			public Optional<Long> resolveParentPostIdForComment(long commentId) {
				return Optional.empty();
			}

			@Override
			public boolean canReceivePostContext(long postId, long recipientId) {
				return false;
			}

			@Override
			public Optional<ResolvedTarget> resolvePostOrCommentTarget(
				@Nullable CurrentUser actor,
				long postId,
				@Nullable Long commentId,
				@Nullable String reviewContextType,
				@Nullable Long reviewContextId) {
				return Optional.empty();
			}
		};
	}
}
