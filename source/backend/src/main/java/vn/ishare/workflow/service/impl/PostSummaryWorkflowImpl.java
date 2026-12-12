package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import vn.ishare.ai.entity.PostSummary;
import vn.ishare.ai.repository.PostSummaryRepository;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.post.entity.Post;
import vn.ishare.post.exception.PostErrorCode;
import vn.ishare.post.service.interfaces.PostQueryService;
import vn.ishare.post.service.interfaces.PostQueryService.PostReadSnapshot;
import vn.ishare.post.spi.PostAiPort;
import vn.ishare.post.text.PostContentTextExtractor;
import vn.ishare.workflow.dto.response.SummaryView;
import vn.ishare.workflow.service.interfaces.PostSummaryWorkflow;

@Service
public class PostSummaryWorkflowImpl implements PostSummaryWorkflow {

	private static final int MIN_WORDS = 300;
	private static final long PROVIDER_TIMEOUT_SECONDS = 10L;
	private static final long RETRY_DELAY_MS = 2_000L;

	private final PostQueryService postQueryService;
	private final PostSummaryRepository summaryRepo;
	private final PostAiPort aiPort;
	private final FeatureSwitchService switches;
	private final SummaryApplyTx applyTx;
	private final Clock clock;
	private final ConcurrentHashMap<SummaryKey, CompletableFuture<SummaryView>> inFlight = new ConcurrentHashMap<>();

	public PostSummaryWorkflowImpl(
		PostQueryService postQueryService,
		PostSummaryRepository summaryRepo,
		PostAiPort aiPort,
		FeatureSwitchService switches,
		SummaryApplyTx applyTx,
		Clock clock) {
		this.postQueryService = postQueryService;
		this.summaryRepo = summaryRepo;
		this.aiPort = aiPort;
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
		Optional<SummaryView> cached = findValidCached(postId, textVersion, clock.instant());
		if (cached.isPresent()) {
			return cached.get();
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

	private Optional<SummaryView> findValidCached(long postId, long textVersion, Instant now) {
		Optional<PostSummary> maybe = summaryRepo.findByPostId(postId);
		if (maybe.isEmpty()) {
			return Optional.empty();
		}
		PostSummary cached = maybe.get();
		Long cachedVersion = cached.getSourceTextVersion();
		if (cachedVersion == null || cachedVersion != textVersion) {
			return Optional.empty();
		}
		Instant expiresAt = cached.getCreatedAt().plus(SummaryApplyTx.CACHE_TTL);
		if (!now.isBefore(expiresAt)) {
			return Optional.empty();
		}
		return Optional.of(new SummaryView(
			postId,
			cached.getContent(),
			cached.getCreatedAt(),
			expiresAt,
			textVersion,
			SummaryApplyTx.DISCLAIMER
		));
	}

	private SummaryView computeAndApply(long postId, long textVersion, @Nullable String title, String plainBody) {
		String summaryText = callProviderWithRetry(title, plainBody);
		return applyTx.apply(postId, textVersion, summaryText);
	}

	private String callProviderWithRetry(@Nullable String title, String plainBody) {
		for (int attempt = 0; attempt < 2; attempt++) {
			try {
				String result = CompletableFuture.supplyAsync(() -> aiPort.summarize(title, plainBody))
					.orTimeout(PROVIDER_TIMEOUT_SECONDS, TimeUnit.SECONDS)
					.join();
				if (result != null && !result.isBlank()) {
					return result.strip();
				}
			} catch (RuntimeException ignored) {
				// Retry once after backoff
			}
			if (attempt == 0) {
				try {
					Thread.sleep(RETRY_DELAY_MS);
				} catch (InterruptedException ie) {
					Thread.currentThread().interrupt();
					break;
				}
			}
		}
		throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE, "Hệ thống đang bận, vui lòng thử lại sau");
	}

	private record SummaryKey(long postId, long textVersion) {}
}
