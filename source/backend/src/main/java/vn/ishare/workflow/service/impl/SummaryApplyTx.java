package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.ai.dto.SummaryCacheView;
import vn.ishare.ai.dto.SummaryComputation;
import vn.ishare.ai.service.interfaces.SummaryService;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.post.entity.Post;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.workflow.dto.response.SummaryView;

@Service
public class SummaryApplyTx {

	public static final Duration CACHE_TTL = SummaryService.CACHE_TTL;
	public static final String DISCLAIMER = "Tóm tắt chưa bao gồm nội dung tệp đính kèm";

	private final PostRepository postRepo;
	private final SummaryService summaryService;
	private final FeatureSwitchService switches;
	private final Clock clock;

	public SummaryApplyTx(
		PostRepository postRepo,
		SummaryService summaryService,
		FeatureSwitchService switches,
		Clock clock) {
		this.postRepo = postRepo;
		this.summaryService = summaryService;
		this.switches = switches;
		this.clock = clock;
	}

	@Transactional
	public SummaryView apply(long postId, SummaryComputation computation) {
		Post post = postRepo.findByIdForUpdate(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));
		if (!switches.isOn(ConfigSwitchName.AI_ENABLED)) {
			throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE, "Hệ thống đang bận, vui lòng thử lại sau");
		}
		if (post.getTextVersion() != computation.textVersion()) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Nội dung bài viết đã thay đổi, vui lòng thử lại");
		}

		Instant now = clock.instant();
		SummaryCacheView stored = summaryService.store(post, computation, now);
		return new SummaryView(
			stored.postId(),
			stored.summary(),
			stored.createdAt(),
			stored.expiresAt(),
			stored.textVersion(),
			DISCLAIMER
		);
	}
}
