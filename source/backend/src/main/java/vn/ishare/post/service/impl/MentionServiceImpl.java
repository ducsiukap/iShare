package vn.ishare.post.service.impl;

import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.notification.dto.MentionNotice;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Mention;
import vn.ishare.post.entity.Post;
import vn.ishare.post.repository.MentionRepository;
import vn.ishare.post.service.interfaces.MentionService;
import vn.ishare.post.text.RichTextMentionParser;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.repository.UserRepository;

@Service
public class MentionServiceImpl implements MentionService {

	private final MentionRepository mentionRepo;
	private final UserRepository userRepo;
	private final NotificationService notificationService;
	private final EntityManager em;

	public MentionServiceImpl(
		MentionRepository mentionRepo,
		UserRepository userRepo,
		NotificationService notificationService,
		EntityManager em) {
		this.mentionRepo = mentionRepo;
		this.userRepo = userRepo;
		this.notificationService = notificationService;
		this.em = em;
	}

	@Override
	@Transactional
	public List<MentionNotice> syncAndNotify(
		ContentTarget target,
		@Nullable String contentJson,
		boolean isPubliclyVisible,
		CurrentUser actor,
		Instant now) {
		Set<Long> desiredIds = RichTextMentionParser.extractDistinctUserIds(contentJson);

		List<Mention> existing = target.postId() != null
			? mentionRepo.findByPostId(target.postId())
			: (target.commentId() != null ? mentionRepo.findByCommentId(target.commentId()) : List.of());

		Map<Long, Mention> existingByUser = new LinkedHashMap<>();
		List<Mention> toDelete = new ArrayList<>();
		for (Mention row : existing) {
			Long uid = row.getMentionedUser() != null ? row.getMentionedUser().getId() : null;
			if (uid == null || !desiredIds.contains(uid) || existingByUser.containsKey(uid)) {
				toDelete.add(row);
			} else {
				existingByUser.put(uid, row);
			}
		}
		if (!toDelete.isEmpty()) {
			mentionRepo.deleteAll(toDelete);
		}

		Post postRef = target.postId() != null ? em.getReference(Post.class, target.postId()) : null;
		Comment commentRef = target.commentId() != null ? em.getReference(Comment.class, target.commentId()) : null;
		User actorRef = em.getReference(User.class, actor.userId());

		List<Mention> toSave = new ArrayList<>();
		List<MentionNotice> notices = new ArrayList<>();

		for (Long uid : desiredIds) {
			if (Objects.equals(uid, actor.userId())) {
				continue;
			}
			Mention row = existingByUser.get(uid);
			User targetUser = row != null ? row.getMentionedUser() : userRepo.findById(uid).orElse(null);
			if (targetUser == null || targetUser.getStatus() != AccountStatus.ACTIVE) {
				continue;
			}
			if (row == null) {
				row = postRef != null
					? Mention.forPost(targetUser, postRef)
					: Mention.forComment(targetUser, Objects.requireNonNull(commentRef));
			}
			if (isPubliclyVisible && row.getNotifiedAt() == null) {
				row.markNotified(now);
				notices.add(notificationService.recordMention(targetUser, actorRef, postRef, commentRef, now));
			}
			toSave.add(row);
		}

		if (!toSave.isEmpty()) {
			mentionRepo.saveAll(toSave);
		}
		return List.copyOf(notices);
	}
}
