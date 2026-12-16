package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.ai.dto.SummaryCacheView;
import vn.ishare.ai.dto.SummaryComputation;
import vn.ishare.ai.service.interfaces.SummaryService;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.post.entity.Post;
import vn.ishare.post.exception.PostErrorCode;
import vn.ishare.post.service.interfaces.PostQueryService;
import vn.ishare.post.text.PostContentTextExtractor;
import vn.ishare.workflow.dto.response.SummaryView;

@Service
public class SummaryApplyTx {

	public static final Duration CACHE_TTL = SummaryService.CACHE_TTL;
	public static final String DISCLAIMER = "Tóm tắt chưa bao gồm nội dung tệp đính kèm";
	static final int MIN_WORDS = 300;

	private final PostQueryService posts;
	private final SummaryService summaryService;
	private final FeatureSwitchService switches;
	private final Clock clock;

	public SummaryApplyTx(
		PostQueryService posts,
		SummaryService summaryService,
		FeatureSwitchService switches,
		Clock clock) {
		this.posts = posts;
		this.summaryService = summaryService;
		this.switches = switches;
		this.clock = clock;
	}

	@Transactional
	public Optional<SummaryView> returnCached(CurrentUser actor, SummaryCacheView cached) {
		requireCurrentPost(actor, cached.postId(), cached.textVersion());
		return clock.instant().isBefore(cached.expiresAt()) ? Optional.of(toView(cached)) : Optional.empty();
	}

	@Transactional
	public SummaryView apply(CurrentUser actor, SummaryComputation computation) {
		Post post = requireCurrentPost(actor, computation.postId(), computation.textVersion());
		Instant now = clock.instant();
		// With the post locked, reuse the result committed by any earlier authorized requester.
		return summaryService.lookup(computation.postId(), computation.textVersion(), now)
			.map(SummaryApplyTx::toView)
			.orElseGet(() -> toView(summaryService.store(post, computation, now)));
	}

	private Post requireCurrentPost(CurrentUser actor, long postId, long textVersion) {
		Post post = posts.requireNormalReadForUpdate(postId, actor).post();
		if (post.getTextVersion() != textVersion) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Nội dung bài viết đã thay đổi, vui lòng thử lại");
		}
		if (PostContentTextExtractor.countWords(post.getTitle(), post.getContent()) < MIN_WORDS) {
			throw new BusinessException(PostErrorCode.SUMMARY_TOO_SHORT);
		}
		if (!switches.isOn(ConfigSwitchName.AI_ENABLED)) {
			throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE, "Hệ thống đang bận, vui lòng thử lại sau");
		}
		return post;
	}

	private static SummaryView toView(SummaryCacheView cached) {
		return new SummaryView(
			cached.postId(),
			cached.summary(),
			cached.createdAt(),
			cached.expiresAt(),
			cached.textVersion(),
			DISCLAIMER
		);
	}
}
