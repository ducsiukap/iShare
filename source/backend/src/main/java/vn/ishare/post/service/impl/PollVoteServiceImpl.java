package vn.ishare.post.service.impl;

import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.PollView;
import vn.ishare.post.entity.Poll;
import vn.ishare.post.entity.PollOption;
import vn.ishare.post.entity.PollSelection;
import vn.ishare.post.entity.Post;
import vn.ishare.post.enums.LockLevel;
import vn.ishare.post.enums.ModState;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.mapper.PollViewMapper;
import vn.ishare.post.repository.PollOptionRepository;
import vn.ishare.post.repository.PollRepository;
import vn.ishare.post.repository.PollSelectionRepository;
import vn.ishare.post.repository.PollSelectionRepository.OptionCount;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.post.service.interfaces.PollVoteService;
import vn.ishare.post.spi.GroupPostPolicy;
import vn.ishare.user.entity.User;
import vn.ishare.user.repository.UserRepository;

@Service
public class PollVoteServiceImpl implements PollVoteService {

	private final UserRepository userRepo;
	private final PostRepository postRepo;
	private final PollRepository pollRepo;
	private final PollOptionRepository pollOptionRepo;
	private final PollSelectionRepository pollSelectionRepo;
	private final GroupPostPolicy groupPolicy;
	private final PollViewMapper pollViewMapper;
	private final EntityManager em;
	private final Clock clock;

	public PollVoteServiceImpl(
		UserRepository userRepo,
		PostRepository postRepo,
		PollRepository pollRepo,
		PollOptionRepository pollOptionRepo,
		PollSelectionRepository pollSelectionRepo,
		GroupPostPolicy groupPolicy,
		PollViewMapper pollViewMapper,
		EntityManager em,
		Clock clock) {
		this.userRepo = userRepo;
		this.postRepo = postRepo;
		this.pollRepo = pollRepo;
		this.pollOptionRepo = pollOptionRepo;
		this.pollSelectionRepo = pollSelectionRepo;
		this.groupPolicy = groupPolicy;
		this.pollViewMapper = pollViewMapper;
		this.em = em;
		this.clock = clock;
	}

	@Override
	@Transactional
	public PollView setVote(CurrentUser actor, long postId, List<Long> optionIds) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		if (optionIds == null) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Danh sách lựa chọn không được trống");
		}

		// Lock order: User -> Post -> Poll, then read Clock.
		userRepo.findByIdForUpdate(actor.userId())
			.orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
		Post post = postRepo.findByIdForUpdate(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết"));

		if (post.isPermanentlyDeleted()
			|| post.getPublishState() != PublishState.PUBLISHED
			|| post.getModState() != ModState.NORMAL) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}

		Long groupId = post.getGroup() != null ? post.getGroup().getId() : null;
		if (groupId != null && !groupPolicy.evaluateNormalRead(actor.userId(), groupId).allowed()) {
			throw new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy bài viết");
		}
		if (!groupPolicy.canInteract(actor.userId(), groupId)) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Bạn không có quyền tương tác tại đây");
		}
		if (post.getLockLevel() == LockLevel.FULLY_LOCKED) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Bài viết đã bị khóa hoàn toàn");
		}

		Poll poll = pollRepo.findByPostIdForUpdate(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Bài viết không có bình chọn"));
		Instant now = clock.instant();
		if (pollViewMapper.isClosed(poll, now)) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Bình chọn đã kết thúc");
		}

		Set<Long> uniqueIds = new LinkedHashSet<>();
		for (Long id : optionIds) {
			if (id == null || !uniqueIds.add(id)) {
				throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Danh sách lựa chọn không hợp lệ hoặc bị trùng");
			}
		}
		if (!poll.isAllowMultiple() && uniqueIds.size() > 1) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Bình chọn chỉ cho phép chọn một phương án");
		}

		long pollId = poll.getId() != null ? poll.getId() : 0L;
		List<PollOption> options = pollOptionRepo.findByPollIdOrderByIdAsc(pollId);
		Map<Long, PollOption> optionById = options.stream()
			.filter(o -> o.getId() != null)
			.collect(Collectors.toMap(PollOption::getId, Function.identity()));
		for (Long id : uniqueIds) {
			if (!optionById.containsKey(id)) {
				throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Lựa chọn không thuộc bình chọn này");
			}
		}

		List<Long> desiredSorted = uniqueIds.stream().sorted().toList();
		List<Long> currentSorted = pollSelectionRepo.findOwnOptionIds(pollId, actor.userId());
		if (!desiredSorted.equals(currentSorted)) {
			pollSelectionRepo.deleteOwnForPoll(pollId, actor.userId());
			if (!desiredSorted.isEmpty()) {
				User voterRef = em.getReference(User.class, actor.userId());
				List<PollSelection> toSave = new ArrayList<>(desiredSorted.size());
				for (Long optId : desiredSorted) {
					toSave.add(PollSelection.of(optionById.get(optId), voterRef));
				}
				pollSelectionRepo.saveAll(toSave);
				pollSelectionRepo.flush();
			}
		}

		List<OptionCount> counts = pollViewMapper.canViewResults(poll, desiredSorted, now)
			? pollSelectionRepo.countByOptionForPoll(pollId)
			: List.of();
		return pollViewMapper.map(poll, options, desiredSorted, counts, now);
	}
}
