package vn.ishare.notification.service.impl;

import jakarta.persistence.EntityManager;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.chat.entity.Conversation;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.notification.dto.response.MuteStateView;
import vn.ishare.notification.entity.MutedConversation;
import vn.ishare.notification.entity.MutedPost;
import vn.ishare.notification.entity.NotificationSetting;
import vn.ishare.notification.mapper.PreferenceMapper;
import vn.ishare.notification.repository.MutedConversationRepository;
import vn.ishare.notification.repository.MutedPostRepository;
import vn.ishare.notification.repository.NotificationSettingRepository;
import vn.ishare.notification.service.interfaces.MuteService;
import vn.ishare.notification.spi.NotificationChatPort;
import vn.ishare.notification.spi.NotificationPostPort;
import vn.ishare.notification.spi.NotificationUserPort;
import vn.ishare.post.entity.Post;
import vn.ishare.user.entity.User;

@Service
public class MuteServiceImpl implements MuteService {

	private final NotificationUserPort userPort;
	private final NotificationPostPort postPort;
	private final NotificationChatPort chatPort;
	private final MutedPostRepository mutedPosts;
	private final MutedConversationRepository mutedConversations;
	private final NotificationSettingRepository notificationSettings;
	private final PreferenceMapper mapper;
	private final EntityManager em;

	public MuteServiceImpl(
		NotificationUserPort userPort,
		NotificationPostPort postPort,
		NotificationChatPort chatPort,
		MutedPostRepository mutedPosts,
		MutedConversationRepository mutedConversations,
		NotificationSettingRepository notificationSettings,
		PreferenceMapper mapper,
		EntityManager em) {
		this.userPort = Objects.requireNonNull(userPort);
		this.postPort = Objects.requireNonNull(postPort);
		this.chatPort = Objects.requireNonNull(chatPort);
		this.mutedPosts = Objects.requireNonNull(mutedPosts);
		this.mutedConversations = Objects.requireNonNull(mutedConversations);
		this.notificationSettings = Objects.requireNonNull(notificationSettings);
		this.mapper = Objects.requireNonNull(mapper);
		this.em = Objects.requireNonNull(em);
	}

	@Override
	@Transactional(readOnly = true)
	public MuteStateView getPostMute(@Nullable CurrentUser actor, long postId) {
		NotificationUserPort.ActorContext reader = userPort.requireAuthenticated(actor);
		NotificationPostPort.PostReference postRef = postPort.requirePreferenceAccess(actor, postId);
		boolean muted = mutedPosts.findByUserIdAndPostId(reader.userId(), postRef.postId()).isPresent();
		return mapper.forPost(postRef.postId(), muted);
	}

	@Override
	@Transactional
	public MuteStateView setPostMute(@Nullable CurrentUser actor, long postId, boolean desired) {
		User userRef = userPort.lockActorReference(actor);
		long uid = actor.userId();
		NotificationPostPort.PostReference postRef = postPort.requirePreferenceAccess(actor, postId);
		long resolvedPostId = postRef.postId();
		boolean current = mutedPosts.findByUserIdAndPostId(uid, resolvedPostId).isPresent();
		if (current != desired) {
			if (desired) {
				mutedPosts.saveAndFlush(MutedPost.create(userRef, em.getReference(Post.class, resolvedPostId)));
			} else {
				mutedPosts.deleteByUserIdAndPostId(uid, resolvedPostId);
			}
		}
		return mapper.forPost(resolvedPostId, desired);
	}

	@Override
	@Transactional
	public MuteStateView setConversationMute(@Nullable CurrentUser actor, long conversationId, boolean desired) {
		User userRef = userPort.lockActorReference(actor);
		long uid = actor.userId();
		NotificationChatPort.ConversationReference convRef = chatPort.requireCurrentMemberForPreference(actor, conversationId);
		long resolvedConvId = convRef.conversationId();
		boolean current = mutedConversations.findByUserIdAndConversationId(uid, resolvedConvId).isPresent();
		if (current != desired) {
			if (desired) {
				mutedConversations.saveAndFlush(
					MutedConversation.create(userRef, em.getReference(Conversation.class, resolvedConvId))
				);
			} else {
				mutedConversations.deleteByUserIdAndConversationId(uid, resolvedConvId);
			}
		}
		return mapper.forConversation(resolvedConvId, desired);
	}

	@Override
	@Transactional(readOnly = true)
	public MuteStateView getGlobalChatMute(@Nullable CurrentUser actor) {
		NotificationUserPort.ActorContext reader = userPort.requireAuthenticated(actor);
		boolean muted = notificationSettings.findByUserId(reader.userId())
			.map(NotificationSetting::isAllChatMuted)
			.orElse(false);
		return mapper.forGlobalChat(muted);
	}

	@Override
	@Transactional
	public MuteStateView setGlobalChatMute(@Nullable CurrentUser actor, boolean desired) {
		User userRef = userPort.lockActorReference(actor);
		long uid = actor.userId();
		NotificationSetting existing = notificationSettings.findByUserId(uid).orElse(null);
		if (existing == null) {
			if (desired) {
				notificationSettings.saveAndFlush(NotificationSetting.create(true, userRef));
			}
		} else if (existing.isAllChatMuted() != desired) {
			existing.setAllChatMuted(desired);
			notificationSettings.saveAndFlush(existing);
		}
		return mapper.forGlobalChat(desired);
	}

	@Override
	@Transactional(readOnly = true)
	public boolean isPostMuted(long userId, long postId) {
		return mutedPosts.existsByUserIdAndPostId(userId, postId);
	}

	@Override
	@Transactional(readOnly = true)
	public boolean isChatMuted(long userId, long conversationId) {
		boolean globalMuted = notificationSettings.findByUserId(userId)
			.map(NotificationSetting::isAllChatMuted)
			.orElse(false);
		if (globalMuted) {
			return true;
		}
		return mutedConversations.existsByUserIdAndConversationId(userId, conversationId);
	}

	@Override
	@Transactional(readOnly = true)
	public Set<Long> mutedConversationIds(long userId) {
		return Set.copyOf(mutedConversations.findMutedConversationIds(userId));
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void clearForDeparture(long userId, long conversationId) {
		mutedConversations.deleteByUserIdAndConversationId(userId, conversationId);
	}
}
