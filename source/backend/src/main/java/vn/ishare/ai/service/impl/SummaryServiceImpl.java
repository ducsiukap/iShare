package vn.ishare.ai.service.impl;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.ai.dto.CallContext;
import vn.ishare.ai.dto.LogicalOutcome;
import vn.ishare.ai.dto.SummaryCacheView;
import vn.ishare.ai.dto.SummaryComputation;
import vn.ishare.ai.dto.SummaryPayload;
import vn.ishare.ai.dto.SummarySnapshot;
import vn.ishare.ai.entity.PostSummary;
import vn.ishare.ai.enums.LogicalStatus;
import vn.ishare.ai.enums.ProviderOperation;
import vn.ishare.ai.repository.PostSummaryRepository;
import vn.ishare.ai.service.interfaces.AiCallExecutor;
import vn.ishare.ai.service.interfaces.SummaryService;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.post.entity.Post;

@Service
public class SummaryServiceImpl implements SummaryService {

	private final PostSummaryRepository summaryRepository;
	private final AiCallExecutor callExecutor;
	private final FeatureSwitchService featureSwitches;

	public SummaryServiceImpl(
		PostSummaryRepository summaryRepository,
		AiCallExecutor callExecutor,
		FeatureSwitchService featureSwitches
	) {
		this.summaryRepository = Objects.requireNonNull(summaryRepository, "summaryRepository must not be null");
		this.callExecutor = Objects.requireNonNull(callExecutor, "callExecutor must not be null");
		this.featureSwitches = Objects.requireNonNull(featureSwitches, "featureSwitches must not be null");
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<SummaryCacheView> lookup(long postId, long expectedTextVersion, Instant now) {
		Objects.requireNonNull(now, "now must not be null");
		if (!featureSwitches.isOn(ConfigSwitchName.AI_ENABLED)) {
			return Optional.empty();
		}
		Optional<PostSummary> maybe = summaryRepository.findByPostId(postId);
		if (maybe.isEmpty()) {
			return Optional.empty();
		}
		PostSummary cached = maybe.get();
		Long cachedVersion = cached.getSourceTextVersion();
		if (cachedVersion == null || cachedVersion != expectedTextVersion) {
			return Optional.empty();
		}
		Instant expiresAt = cached.getCreatedAt().plus(CACHE_TTL);
		if (!now.isBefore(expiresAt)) {
			return Optional.empty();
		}
		return Optional.of(new SummaryCacheView(
			postId,
			cached.getContent(),
			cached.getCreatedAt(),
			expiresAt,
			expectedTextVersion
		));
	}

	@Override
	public LogicalOutcome<SummaryComputation> generate(SummarySnapshot snapshot, CallContext context) {
		Objects.requireNonNull(snapshot, "snapshot must not be null");
		Objects.requireNonNull(context, "context must not be null");

		LogicalOutcome<String> outcome = callExecutor.execute(
			ProviderOperation.SUMMARY,
			new SummaryPayload(snapshot.title(), snapshot.plainBody()),
			context
		);
		if (outcome.status() == LogicalStatus.AI_OFF) {
			return LogicalOutcome.aiOff(outcome.attemptsUsed(), context.logicalCallId());
		}
		if (outcome.status() == LogicalStatus.FAILED) {
			return LogicalOutcome.failed(outcome.raw(), outcome.attemptsUsed(), context.logicalCallId(), outcome.errorCode());
		}
		if (outcome.status() == LogicalStatus.INVALID_OUTPUT) {
			return LogicalOutcome.invalidOutput(outcome.raw(), outcome.attemptsUsed(), context.logicalCallId(), outcome.errorCode());
		}
		String text = outcome.value();
		if (text == null || text.isBlank()) {
			return LogicalOutcome.invalidOutput(outcome.raw(), outcome.attemptsUsed(), context.logicalCallId(), "BLANK_SUMMARY");
		}
		SummaryComputation computation = new SummaryComputation(
			snapshot.postId(),
			snapshot.textVersion(),
			text.strip(),
			context.logicalCallId()
		);
		return LogicalOutcome.success(computation, outcome.raw(), outcome.attemptsUsed(), context.logicalCallId());
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public SummaryCacheView store(Post postRef, SummaryComputation computation, Instant now) {
		Objects.requireNonNull(postRef, "postRef must not be null");
		Objects.requireNonNull(computation, "computation must not be null");
		Objects.requireNonNull(now, "now must not be null");

		Long postId = postRef.getId();
		if (postId == null) {
			throw new IllegalArgumentException("postRef must have a persisted id");
		}
		PostSummary entity = summaryRepository.findByPostId(postId)
			.map(existing -> {
				existing.refresh(computation.summaryText(), now, computation.textVersion());
				return existing;
			})
			.orElseGet(() -> new PostSummary(computation.summaryText(), now, postRef, computation.textVersion()));
		summaryRepository.save(entity);

		return new SummaryCacheView(
			postId,
			computation.summaryText(),
			now,
			now.plus(CACHE_TTL),
			computation.textVersion()
		);
	}

	@Override
	@Transactional
	public void invalidate(long postId) {
		summaryRepository.deleteByPostId(postId);
	}

	@Override
	@Transactional
	public int evictExpired(Instant now) {
		Objects.requireNonNull(now, "now must not be null");
		return summaryRepository.deleteExpired(now.minus(CACHE_TTL));
	}
}
