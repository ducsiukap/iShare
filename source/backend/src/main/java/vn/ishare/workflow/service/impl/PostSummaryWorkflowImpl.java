package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import vn.ishare.ai.dto.CallContext;
import vn.ishare.ai.dto.LogicalOutcome;
import vn.ishare.ai.dto.SummaryCacheView;
import vn.ishare.ai.dto.SummaryComputation;
import vn.ishare.ai.dto.SummarySnapshot;
import vn.ishare.ai.enums.LogicalStatus;
import vn.ishare.ai.enums.ProviderOperation;
import vn.ishare.ai.service.interfaces.SummaryService;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.post.entity.Post;
import vn.ishare.post.exception.PostErrorCode;
import vn.ishare.post.service.interfaces.PostQueryService;
import vn.ishare.post.service.interfaces.PostQueryService.PostReadSnapshot;
import vn.ishare.post.text.PostContentTextExtractor;
import vn.ishare.workflow.dto.response.SummaryView;
import vn.ishare.workflow.service.interfaces.PostSummaryWorkflow;

@Service
public class PostSummaryWorkflowImpl implements PostSummaryWorkflow {

	private static final int MIN_WORDS = 300;

	private final PostQueryService postQueryService;
	private final SummaryService summaryService;
	private final FeatureSwitchService switches;
	private final SummaryApplyTx applyTx;
	private final Clock clock;
	private final ConcurrentHashMap<SummaryKey, CompletableFuture<SummaryView>> inFlight = new ConcurrentHashMap<>();

	public PostSummaryWorkflowImpl(
		PostQueryService postQueryService,
		SummaryService summaryService,
		FeatureSwitchService switches,
		SummaryApplyTx applyTx,
		Clock clock) {
		this.postQueryService = postQueryService;
		this.summaryService = summaryService;
		this.switches = switches;
		this.applyTx = applyTx;
		this.clock = clock;
	}

	@Override
	public SummaryView request(@Nullable CurrentUser actor, long postId) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		PostReadSnapshot snapshot = postQueryService.requireNormalRead(postId, actor);
		Post post = snapshot.post();
		int wordCount = PostContentTextExtractor.countWords(post.getTitle(), post.getContent());
		if (wordCount < MIN_WORDS) {
			throw new BusinessException(PostErrorCode.SUMMARY_TOO_SHORT);
		}
		if (!switches.isOn(ConfigSwitchName.AI_ENABLED)) {
			throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE, "Hệ thống đang bận, vui lòng thử lại sau");
		}

		long textVersion = post.getTextVersion();
		Optional<SummaryCacheView> cached = summaryService.lookup(postId, textVersion, clock.instant());
		if (cached.isPresent()) {
			SummaryCacheView hit = cached.get();
			return new SummaryView(
				hit.postId(),
				hit.summary(),
				hit.createdAt(),
				hit.expiresAt(),
				hit.textVersion(),
				SummaryApplyTx.DISCLAIMER
			);
		}

		String title = post.getTitle();
		String plainBody = PostContentTextExtractor.extractPlainText(post.getContent());
		SummaryKey key = new SummaryKey(postId, textVersion);
		CompletableFuture<SummaryView> future = inFlight.computeIfAbsent(
			key,
			k -> CompletableFuture.supplyAsync(() -> computeAndApply(postId, textVersion, title, plainBody))
		);
		try {
			return future.join();
		} catch (CompletionException ex) {
			if (ex.getCause() instanceof BusinessException be) {
				throw be;
			}
			throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE, "Hệ thống đang bận, vui lòng thử lại sau");
		} finally {
			inFlight.remove(key, future);
		}
	}

	private SummaryView computeAndApply(long postId, long textVersion, @Nullable String title, String plainBody) {
		SummarySnapshot summarySnapshot = new SummarySnapshot(postId, textVersion, title, plainBody);
		LogicalOutcome<SummaryComputation> outcome = summaryService.generate(
			summarySnapshot,
			CallContext.inline(ProviderOperation.SUMMARY, textVersion)
		);
		if (outcome.status() != LogicalStatus.SUCCESS || outcome.value() == null) {
			throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE, "Hệ thống đang bận, vui lòng thử lại sau");
		}
		return applyTx.apply(postId, outcome.value());
	}

	private record SummaryKey(long postId, long textVersion) {}
}
