package vn.ishare.ai.service.impl;

import java.time.Duration;
import java.util.Objects;
import org.springframework.stereotype.Service;
import vn.ishare.ai.client.OpenAiClient;
import vn.ishare.ai.client.ProviderException;
import vn.ishare.ai.client.ProviderReply;
import vn.ishare.ai.dto.AttemptContext;
import vn.ishare.ai.dto.AttemptOutcome;
import vn.ishare.ai.dto.CallContext;
import vn.ishare.ai.dto.LogicalOutcome;
import vn.ishare.ai.enums.AttemptStatus;
import vn.ishare.ai.enums.ProviderOperation;
import vn.ishare.ai.enums.RetryOwner;
import vn.ishare.ai.service.interfaces.AiCallExecutor;
import vn.ishare.ai.service.interfaces.AiRetryPolicy;
import vn.ishare.ai.service.interfaces.DelayClock;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.service.interfaces.FeatureSwitchService;

@Service
public class AiCallExecutorImpl implements AiCallExecutor {

	private final OpenAiClient openAiClient;
	private final FeatureSwitchService featureSwitches;
	private final AiRetryPolicy retryPolicy;
	private final DelayClock delayClock;

	public AiCallExecutorImpl(
		OpenAiClient openAiClient,
		FeatureSwitchService featureSwitches,
		AiRetryPolicy retryPolicy,
		DelayClock delayClock
	) {
		this.openAiClient = openAiClient;
		this.featureSwitches = featureSwitches;
		this.retryPolicy = retryPolicy;
		this.delayClock = delayClock;
	}

	@Override
	public LogicalOutcome<String> execute(ProviderOperation operation, Object payload, CallContext context) {
		Objects.requireNonNull(operation, "operation must not be null");
		Objects.requireNonNull(payload, "payload must not be null");
		Objects.requireNonNull(context, "context must not be null");
		if (context.retryOwner() != RetryOwner.INLINE) {
			throw new IllegalArgumentException("execute() requires RetryOwner.INLINE");
		}
		if (context.operation() != operation) {
			throw new IllegalArgumentException("CallContext operation mismatch");
		}
		if (!isOperationEnabled(operation)) {
			return LogicalOutcome.aiOff(0, context.logicalCallId());
		}

		Duration timeout = retryPolicy.timeoutFor(operation);
		AttemptOutcome<String> first = invokeOnce(operation, payload, timeout);
		if (first.isSuccess()) {
			return LogicalOutcome.success(first.value(), first.raw(), 1, context.logicalCallId());
		}
		if (!retryPolicy.canRetry(1, first)) {
			return mapTerminalFailure(first, 1, context);
		}

		delayClock.waitDelay(retryPolicy.delayAfterFailure());
		if (!isOperationEnabled(operation)) {
			return LogicalOutcome.aiOff(1, context.logicalCallId());
		}

		AttemptOutcome<String> second = invokeOnce(operation, payload, timeout);
		if (second.isSuccess()) {
			return LogicalOutcome.success(second.value(), second.raw(), 2, context.logicalCallId());
		}
		return mapTerminalFailure(second, 2, context);
	}

	@Override
	public AttemptOutcome<String> attempt(ProviderOperation operation, Object payload, AttemptContext context) {
		Objects.requireNonNull(operation, "operation must not be null");
		Objects.requireNonNull(payload, "payload must not be null");
		Objects.requireNonNull(context, "context must not be null");
		if (context.retryOwner() != RetryOwner.CALLER) {
			throw new IllegalArgumentException("attempt() requires RetryOwner.CALLER");
		}
		if (!context.reserved()) {
			throw new IllegalArgumentException("Caller-managed attempt requires reserved=true");
		}
		if (context.operation() != operation) {
			throw new IllegalArgumentException("AttemptContext operation mismatch");
		}
		if (!isOperationEnabled(operation)) {
			return AttemptOutcome.aiOff();
		}
		return invokeOnce(operation, payload, retryPolicy.timeoutFor(operation));
	}

	private AttemptOutcome<String> invokeOnce(ProviderOperation operation, Object payload, Duration timeout) {
		try {
			ProviderReply reply = openAiClient.callOnce(operation, payload, timeout);
			return AttemptOutcome.success(reply.raw(), reply.raw());
		} catch (ProviderException ex) {
			if (ex.getStatus() == AttemptStatus.TIMEOUT) {
				return AttemptOutcome.timeout();
			}
			return AttemptOutcome.providerError(ex.getErrorCode());
		} catch (RuntimeException ex) {
			return AttemptOutcome.providerError("PROVIDER_ERROR");
		}
	}

	private LogicalOutcome<String> mapTerminalFailure(AttemptOutcome<String> outcome, int attemptsUsed, CallContext context) {
		if (outcome.status() == AttemptStatus.INVALID_OUTPUT) {
			return LogicalOutcome.invalidOutput(outcome.raw(), attemptsUsed, context.logicalCallId(), outcome.errorCode());
		}
		return LogicalOutcome.failed(outcome.raw(), attemptsUsed, context.logicalCallId(), outcome.errorCode());
	}

	private boolean isOperationEnabled(ProviderOperation operation) {
		return switch (operation) {
			case SUMMARY -> featureSwitches.isOn(ConfigSwitchName.AI_ENABLED);
			case MODERATION -> featureSwitches.isAiOn(ConfigSwitchName.AI_MODERATION);
			case POST_EMBEDDING, QUERY_EMBEDDING -> featureSwitches.isAiOn(ConfigSwitchName.AI_SEARCH);
			case TOPIC_SUGGESTION -> featureSwitches.isAiOn(ConfigSwitchName.AI_TOPIC_SUGGESTION);
		};
	}
}
