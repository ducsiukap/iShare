package vn.ishare.ai.service.impl;

import java.net.URI;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import vn.ishare.ai.dto.AiDecisionView;
import vn.ishare.ai.dto.AiLogEnvelope;
import vn.ishare.ai.dto.AiSubject;
import vn.ishare.ai.dto.AttemptContext;
import vn.ishare.ai.dto.AttemptOutcome;
import vn.ishare.ai.dto.CallContext;
import vn.ishare.ai.dto.EmbeddingPayload;
import vn.ishare.ai.dto.EmbeddingResult;
import vn.ishare.ai.dto.FourScores;
import vn.ishare.ai.dto.ImageInput;
import vn.ishare.ai.dto.LogicalOutcome;
import vn.ishare.ai.dto.ModerationResult;
import vn.ishare.ai.dto.ScanInput;
import vn.ishare.ai.dto.TopicSuggestionPayload;
import vn.ishare.ai.dto.TopicSuggestionResult;
import vn.ishare.ai.enums.AiCallType;
import vn.ishare.ai.enums.EmbeddingOutcome;
import vn.ishare.ai.enums.LogicalStatus;
import vn.ishare.ai.enums.ProviderOperation;
import vn.ishare.ai.enums.ScanOutcome;
import vn.ishare.ai.enums.SuggestionOutcome;
import vn.ishare.ai.mapper.EmbeddingMapper;
import vn.ishare.ai.mapper.ModerationResultMapper;
import vn.ishare.ai.mapper.TopicResponseMapper;
import vn.ishare.ai.service.interfaces.AiCallExecutor;
import vn.ishare.ai.service.interfaces.AiDecisionLogService;
import vn.ishare.ai.service.interfaces.AiService;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.service.interfaces.FeatureSwitchService;

@Service
public class AiServiceImpl implements AiService {

	private final AiCallExecutor callExecutor;
	private final ModerationResultMapper moderationMapper;
	private final EmbeddingMapper embeddingMapper;
	private final TopicResponseMapper topicMapper;
	private final AiDecisionLogService decisionLogService;
	private final FeatureSwitchService featureSwitches;
	private final Clock clock;

	public AiServiceImpl(
		AiCallExecutor callExecutor,
		ModerationResultMapper moderationMapper,
		AiDecisionLogService decisionLogService,
		FeatureSwitchService featureSwitches,
		Clock clock
	) {
		this(
			callExecutor,
			moderationMapper,
			new EmbeddingMapper(),
			new TopicResponseMapper(),
			decisionLogService,
			featureSwitches,
			clock
		);
	}

	public AiServiceImpl(
		AiCallExecutor callExecutor,
		ModerationResultMapper moderationMapper,
		EmbeddingMapper embeddingMapper,
		AiDecisionLogService decisionLogService,
		FeatureSwitchService featureSwitches,
		Clock clock
	) {
		this(
			callExecutor,
			moderationMapper,
			embeddingMapper,
			new TopicResponseMapper(),
			decisionLogService,
			featureSwitches,
			clock
		);
	}

	@Autowired
	public AiServiceImpl(
		AiCallExecutor callExecutor,
		ModerationResultMapper moderationMapper,
		EmbeddingMapper embeddingMapper,
		TopicResponseMapper topicMapper,
		AiDecisionLogService decisionLogService,
		FeatureSwitchService featureSwitches,
		Clock clock
	) {
		this.callExecutor = Objects.requireNonNull(callExecutor, "callExecutor must not be null");
		this.moderationMapper = Objects.requireNonNull(moderationMapper, "moderationMapper must not be null");
		this.embeddingMapper = Objects.requireNonNull(embeddingMapper, "embeddingMapper must not be null");
		this.topicMapper = Objects.requireNonNull(topicMapper, "topicMapper must not be null");
		this.decisionLogService = Objects.requireNonNull(decisionLogService, "decisionLogService must not be null");
		this.featureSwitches = Objects.requireNonNull(featureSwitches, "featureSwitches must not be null");
		this.clock = Objects.requireNonNull(clock, "clock must not be null");
	}

	@Override
	public ModerationResult scan(ScanInput input, AiSubject subject, CallContext context) {
		Objects.requireNonNull(input, "input must not be null");
		Objects.requireNonNull(subject, "subject must not be null");
		Objects.requireNonNull(context, "context must not be null");
		validateImageAllowlist(input.images());

		LogicalOutcome<String> outcome = callExecutor.execute(ProviderOperation.MODERATION, input, context);
		if (outcome.status() == LogicalStatus.AI_OFF && outcome.attemptsUsed() == 0) {
			return ModerationResult.aiOff(context.logicalCallId());
		}

		ModerationResult result = toModerationResult(
			outcome.status(),
			outcome.value(),
			outcome.raw(),
			context.logicalCallId()
		);
		recordModerationOutcome(result, subject);
		return result;
	}

	@Override
	public ModerationResult scanAttempt(ScanInput input, AttemptContext context) {
		Objects.requireNonNull(input, "input must not be null");
		Objects.requireNonNull(context, "context must not be null");
		validateImageAllowlist(input.images());

		AttemptOutcome<String> outcome = callExecutor.attempt(ProviderOperation.MODERATION, input, context);
		return switch (outcome.status()) {
			case AI_OFF -> ModerationResult.aiOff(context.logicalCallId());
			case PROVIDER_ERROR, TIMEOUT -> ModerationResult.failed(outcome.raw(), context.logicalCallId());
			case INVALID_OUTPUT -> ModerationResult.invalidOutput(outcome.raw(), context.logicalCallId());
			case SUCCESS -> parseAndClassify(outcome.value(), outcome.raw(), context.logicalCallId());
		};
	}

	@Override
	public EmbeddingResult embed(@Nullable String title, String plainBody, AiSubject subject, CallContext context) {
		Objects.requireNonNull(plainBody, "plainBody must not be null");
		Objects.requireNonNull(subject, "subject must not be null");
		Objects.requireNonNull(context, "context must not be null");

		LogicalOutcome<String> outcome = callExecutor.execute(
			ProviderOperation.POST_EMBEDDING,
			new EmbeddingPayload(title, plainBody),
			context
		);
		if (outcome.status() == LogicalStatus.AI_OFF && outcome.attemptsUsed() == 0) {
			return EmbeddingResult.aiOff(context.logicalCallId());
		}

		EmbeddingResult result = toEmbeddingResult(
			outcome.status(),
			outcome.value(),
			outcome.raw(),
			context.logicalCallId()
		);
		AiLogEnvelope envelope = new AiLogEnvelope(
			result.callId(),
			AiCallType.POST_EMBEDDING,
			result.status() == EmbeddingOutcome.SUCCESS,
			result.raw(),
			clock.instant(),
			null
		);
		decisionLogService.record(envelope, subject);
		return result;
	}

	@Override
	public EmbeddingResult embedAttempt(@Nullable String title, String plainBody, AttemptContext context) {
		Objects.requireNonNull(plainBody, "plainBody must not be null");
		Objects.requireNonNull(context, "context must not be null");

		AttemptOutcome<String> outcome = callExecutor.attempt(
			ProviderOperation.POST_EMBEDDING,
			new EmbeddingPayload(title, plainBody),
			context
		);
		return switch (outcome.status()) {
			case AI_OFF -> EmbeddingResult.aiOff(context.logicalCallId());
			case PROVIDER_ERROR, TIMEOUT -> EmbeddingResult.failed(outcome.raw(), context.logicalCallId());
			case INVALID_OUTPUT -> EmbeddingResult.invalidOutput(outcome.raw(), context.logicalCallId());
			case SUCCESS -> parseAndValidateEmbedding(outcome.value(), outcome.raw(), context.logicalCallId());
		};
	}

	@Override
	public EmbeddingResult embedQuery(String normalizedQuery, CallContext context) {
		Objects.requireNonNull(normalizedQuery, "normalizedQuery must not be null");
		if (normalizedQuery.isBlank()) {
			throw new IllegalArgumentException("normalizedQuery must not be blank");
		}
		Objects.requireNonNull(context, "context must not be null");

		LogicalOutcome<String> outcome = callExecutor.execute(
			ProviderOperation.QUERY_EMBEDDING,
			normalizedQuery,
			context
		);
		return toEmbeddingResult(
			outcome.status(),
			outcome.value(),
			outcome.raw(),
			context.logicalCallId()
		);
	}

	@Override
	public TopicSuggestionResult suggestTopics(
		@Nullable String title,
		String plainBody,
		List<String> catalogNames,
		@Nullable AiSubject subject,
		CallContext context
	) {
		Objects.requireNonNull(plainBody, "plainBody must not be null");
		Objects.requireNonNull(catalogNames, "catalogNames must not be null");
		Objects.requireNonNull(context, "context must not be null");

		LogicalOutcome<String> outcome = callExecutor.execute(
			ProviderOperation.TOPIC_SUGGESTION,
			new TopicSuggestionPayload(title, plainBody, catalogNames),
			context
		);
		if (outcome.status() == LogicalStatus.AI_OFF && outcome.attemptsUsed() == 0) {
			return TopicSuggestionResult.aiOff(context.logicalCallId());
		}

		TopicSuggestionResult result = toTopicSuggestionResult(
			outcome.status(),
			outcome.value(),
			outcome.raw(),
			context.logicalCallId()
		);
		if (subject != null) {
			AiLogEnvelope envelope = new AiLogEnvelope(
				result.callId(),
				AiCallType.TOPIC_SUGGESTION,
				result.status() == SuggestionOutcome.SUCCESS,
				result.rawOutput(),
				clock.instant(),
				null
			);
			decisionLogService.record(envelope, subject);
		}
		return result;
	}

	@Override
	public boolean isAvailable(ConfigSwitchName feature) {
		Objects.requireNonNull(feature, "feature must not be null");
		if (feature == ConfigSwitchName.AI_ENABLED) {
			return featureSwitches.isOn(ConfigSwitchName.AI_ENABLED);
		}
		return featureSwitches.isAiOn(feature);
	}

	@Override
	public List<AiDecisionView> decisionsFor(AiSubject subject) {
		return decisionLogService.decisionsFor(subject);
	}

	private ModerationResult toModerationResult(
		LogicalStatus status,
		@Nullable String value,
		@Nullable String raw,
		UUID callId
	) {
		return switch (status) {
			case AI_OFF -> ModerationResult.aiOff(callId);
			case FAILED -> ModerationResult.failed(raw, callId);
			case INVALID_OUTPUT -> ModerationResult.invalidOutput(raw, callId);
			case SUCCESS -> parseAndClassify(value, raw, callId);
		};
	}

	private ModerationResult parseAndClassify(@Nullable String value, @Nullable String raw, UUID callId) {
		if (value == null) {
			return ModerationResult.invalidOutput(raw, callId);
		}
		try {
			FourScores scores = moderationMapper.parse(value);
			return moderationMapper.classify(scores, raw, callId);
		} catch (IllegalArgumentException ex) {
			return ModerationResult.invalidOutput(raw, callId);
		}
	}

	private TopicSuggestionResult toTopicSuggestionResult(
		LogicalStatus status,
		@Nullable String value,
		@Nullable String raw,
		UUID callId
	) {
		return switch (status) {
			case AI_OFF -> TopicSuggestionResult.aiOff(callId);
			case FAILED -> TopicSuggestionResult.failed(raw, callId);
			case INVALID_OUTPUT -> TopicSuggestionResult.invalidOutput(raw, callId);
			case SUCCESS -> parseTopicNames(value, raw, callId);
		};
	}

	private TopicSuggestionResult parseTopicNames(@Nullable String value, @Nullable String raw, UUID callId) {
		if (value == null) {
			return TopicSuggestionResult.invalidOutput(raw, callId);
		}
		try {
			List<String> names = topicMapper.parseNames(value);
			return TopicSuggestionResult.success(names, raw, callId);
		} catch (IllegalArgumentException ex) {
			return TopicSuggestionResult.invalidOutput(raw, callId);
		}
	}

	private EmbeddingResult toEmbeddingResult(
		LogicalStatus status,
		@Nullable String value,
		@Nullable String raw,
		UUID callId
	) {
		return switch (status) {
			case AI_OFF -> EmbeddingResult.aiOff(callId);
			case FAILED -> EmbeddingResult.failed(raw, callId);
			case INVALID_OUTPUT -> EmbeddingResult.invalidOutput(raw, callId);
			case SUCCESS -> parseAndValidateEmbedding(value, raw, callId);
		};
	}

	private EmbeddingResult parseAndValidateEmbedding(@Nullable String value, @Nullable String raw, UUID callId) {
		if (value == null) {
			return EmbeddingResult.invalidOutput(raw, callId);
		}
		try {
			float[] vector = embeddingMapper.parse(value);
			return EmbeddingResult.success(vector, raw, callId);
		} catch (IllegalArgumentException ex) {
			return EmbeddingResult.invalidOutput(raw, callId);
		}
	}

	private void recordModerationOutcome(ModerationResult result, AiSubject subject) {
		boolean success = result.status() == ScanOutcome.SCORED;
		AiLogEnvelope envelope = new AiLogEnvelope(
			result.callId(),
			AiCallType.MODERATION_SCAN,
			success,
			result.raw(),
			clock.instant(),
			success ? result.band() : null
		);
		decisionLogService.record(envelope, subject);
	}

	private static void validateImageAllowlist(List<ImageInput> images) {
		for (ImageInput img : images) {
			URI uri = URI.create(img.url().trim());
			String scheme = uri.getScheme();
			if (scheme == null || !"https".equals(scheme.toLowerCase(Locale.ROOT)) || uri.getHost() == null) {
				throw new IllegalArgumentException("Moderation image URL must be a valid HTTPS URL");
			}
		}
	}
}
