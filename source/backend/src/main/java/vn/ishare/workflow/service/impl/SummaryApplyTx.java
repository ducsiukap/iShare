package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.ai.entity.PostSummary;
import vn.ishare.ai.repository.PostSummaryRepository;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.post.entity.Post;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.workflow.dto.response.SummaryView;

@Service
public class SummaryApplyTx {

	public static final Duration CACHE_TTL = Duration.ofHours(24);
	public static final String DISCLAIMER = "Tóm tắt chưa bao gồm nội dung tệp đính kèm";

	private final PostRepository postRepo;
	private final PostSummaryRepository summaryRepo;
	private final FeatureSwitchService switches;
	private final Clock clock;

	public SummaryApplyTx(
		PostRepository postRepo,
		PostSummaryRepository summaryRepo,
		FeatureSwitchService switches,
		Clock clock) {
		this.postRepo = postRepo;
		this.summaryRepo = summaryRepo;
		this.switches = switches;
		this.clock = clock;
	}

	@Transactional
	public SummaryView apply(long postId, long expectedTextVersion, String summaryText) {
		Post post = postRepo.findByIdForUpdate(postId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND));
		if (!switches.isOn(ConfigSwitchName.AI_ENABLED)) {
			throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE, "Hệ thống đang bận, vui lòng thử lại sau");
		}
		if (post.getTextVersion() != expectedTextVersion) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Nội dung bài viết đã thay đổi, vui lòng thử lại");
		}

		Instant now = clock.instant();
		PostSummary entity = summaryRepo.findByPostId(postId)
			.map(existing -> {
				existing.refresh(summaryText, now, expectedTextVersion);
				return existing;
			})
			.orElseGet(() -> new PostSummary(summaryText, now, post, expectedTextVersion));
		summaryRepo.save(entity);

		return new SummaryView(
			postId,
			summaryText,
			now,
			now.plus(CACHE_TTL),
			expectedTextVersion,
			DISCLAIMER
		);
	}
}
