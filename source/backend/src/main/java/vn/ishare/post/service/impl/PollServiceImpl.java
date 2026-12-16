package vn.ishare.post.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.PollView;
import vn.ishare.post.entity.Poll;
import vn.ishare.post.entity.PollOption;
import vn.ishare.post.entity.Post;
import vn.ishare.post.enums.LockLevel;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.mapper.PollViewMapper;
import vn.ishare.post.repository.PollOptionRepository;
import vn.ishare.post.repository.PollRepository;
import vn.ishare.post.repository.PollSelectionRepository;
import vn.ishare.post.repository.PollSelectionRepository.OptionCount;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.service.interfaces.PollService;
import vn.ishare.post.service.interfaces.PostRescanService;
import vn.ishare.user.repository.UserRepository;

@Service
public class PollServiceImpl implements PollService {

	private static final int MAX_POLL_OPTIONS = 10;

	private final UserRepository userRepo;
	private final PostRepository postRepo;
	private final PollRepository pollRepo;
	private final PollOptionRepository pollOptionRepo;
	private final PollSelectionRepository pollSelectionRepo;
	private final PollViewMapper pollViewMapper;
	private final Clock clock;
	private @Nullable PostRescanService rescans;

	@Autowired
	public void setRescans(PostRescanService rescans) {
		this.rescans = rescans;
	}

	public PollServiceImpl(
		UserRepository userRepo,
		PostRepository postRepo,
		PollRepository pollRepo,
		PollOptionRepository pollOptionRepo,
		PollSelectionRepository pollSelectionRepo,
		PollViewMapper pollViewMapper,
		Clock clock) {
		this.userRepo = userRepo;
		this.postRepo = postRepo;
		this.pollRepo = pollRepo;
		this.pollOptionRepo = pollOptionRepo;
		this.pollSelectionRepo = pollSelectionRepo;
		this.pollViewMapper = pollViewMapper;
		this.clock = clock;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public PollMutationResult changeDeadline(CurrentUser actor, long postId, Instant expiresAt) {
		if (expiresAt == null) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Thời hạn bình chọn không được trống");
		}
		LockedPollContext ctx = lockAuthorPoll(actor, postId);
		Instant now = ctx.now();
		if (ctx.poll().isEffectivelyClosed(now)) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Bình chọn đã kết thúc");
		}
		if (expiresAt.isBefore(now)) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Thời hạn bình chọn không được ở quá khứ");
		}
		boolean closedNow = ctx.poll().changeDeadline(expiresAt, now);
		pollRepo.saveAndFlush(ctx.poll());

		long pollId = ctx.poll().getId() != null ? ctx.poll().getId() : 0L;
		List<Long> recipients = closedNow ? collectRecipientIds(ctx.post(), pollId) : List.of();
		PollView view = buildView(ctx.poll(), pollId, actor.userId(), now);
		return new PollMutationResult(view, closedNow, ctx.post(), recipients, now);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public PollMutationResult closeNow(CurrentUser actor, long postId) {
		LockedPollContext ctx = lockAuthorPoll(actor, postId);
		Instant now = ctx.now();
		if (ctx.poll().isEffectivelyClosed(now)) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Bình chọn đã kết thúc");
		}
		boolean closedNow = ctx.poll().endNow(now);
		pollRepo.saveAndFlush(ctx.poll());

		long pollId = ctx.poll().getId() != null ? ctx.poll().getId() : 0L;
		List<Long> recipients = closedNow ? collectRecipientIds(ctx.post(), pollId) : List.of();
		PollView view = buildView(ctx.poll(), pollId, actor.userId(), now);
		return new PollMutationResult(view, closedNow, ctx.post(), recipients, now);
	}

	@Override
	@Transactional
	public PollView appendOption(CurrentUser actor, long postId, String label) {
		if (label == null || label.isBlank()) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Nhãn lựa chọn không được trống");
		}
		LockedPollContext ctx = lockAuthorPoll(actor, postId);
		Instant now = ctx.now();
		if (ctx.poll().isEffectivelyClosed(now)) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Bình chọn đã kết thúc");
		}
		long pollId = ctx.poll().getId() != null ? ctx.poll().getId() : 0L;
		int count = pollOptionRepo.countByPollId(pollId);
		if (count >= MAX_POLL_OPTIONS) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Bình chọn tối đa 10 lựa chọn");
		}
		pollOptionRepo.saveAndFlush(new PollOption(label.strip(), ctx.poll()));
		ctx.post().bumpScanVersion();
		if (rescans != null) rescans.enqueuePublishedRevision(ctx.post());
		return buildView(ctx.poll(), pollId, actor.userId(), now);
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public @Nullable PollCloseResult closeDuePoll(long postId) {
		Post post = postRepo.findByIdForUpdate(postId).orElse(null);
		if (post == null || post.isPermanentlyDeleted()) {
			return null;
		}
		Poll poll = pollRepo.findByPostIdForUpdate(postId).orElse(null);
		if (poll == null) {
			return null;
		}
		Instant now = clock.instant();
		if (!poll.closeIfDue(now)) {
			return null;
		}
		pollRepo.saveAndFlush(poll);
		long pollId = poll.getId() != null ? poll.getId() : 0L;
		List<Long> recipients = collectRecipientIds(post, pollId);
		return new PollCloseResult(post, recipients, now);
	}

	private LockedPollContext lockAuthorPoll(CurrentUser actor, long postId) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		userRepo.findByIdForUpdate(actor.userId())
			.orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
		Post post = postRepo.findByIdForUpdate(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết"));
		if (post.isPermanentlyDeleted()) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}
		if (post.getAuthor() == null || !Objects.equals(post.getAuthor().getId(), actor.userId())) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Chỉ tác giả mới có quyền quản lý bình chọn");
		}
		if (post.getPublishState() == PublishState.DELETED) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Không thể quản lý bình chọn trên bài viết đã xóa");
		}
		if (post.getLockLevel() == LockLevel.FULLY_LOCKED) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Bài viết đã bị khóa hoàn toàn");
		}
		Poll poll = pollRepo.findByPostIdForUpdate(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Bài viết không có bình chọn"));
		Instant now = clock.instant();
		return new LockedPollContext(post, poll, now);
	}

	private PollView buildView(Poll poll, long pollId, long actorId, Instant now) {
		List<PollOption> options = pollOptionRepo.findByPollIdOrderByIdAsc(pollId);
		List<Long> ownIds = pollSelectionRepo.findOwnOptionIds(pollId, actorId);
		List<OptionCount> counts = pollViewMapper.canViewResults(poll, ownIds, now)
			? pollSelectionRepo.countByOptionForPoll(pollId)
			: List.of();
		return pollViewMapper.map(poll, options, ownIds, counts, now);
	}

	private List<Long> collectRecipientIds(Post post, long pollId) {
		Set<Long> ids = new LinkedHashSet<>();
		if (post.getAuthor() != null && post.getAuthor().getId() != null) {
			ids.add(post.getAuthor().getId());
		}
		ids.addAll(pollSelectionRepo.findDistinctVoterIdsByPollId(pollId));
		return new ArrayList<>(ids);
	}

	private record LockedPollContext(Post post, Poll poll, Instant now) {}
}
