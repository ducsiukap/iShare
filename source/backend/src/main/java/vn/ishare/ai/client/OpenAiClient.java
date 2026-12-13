package vn.ishare.ai.client;

import java.time.Duration;
import vn.ishare.ai.enums.ProviderOperation;

/** Single-attempt SDK transport adapter; must never perform internal SDK retries. */
public interface OpenAiClient {

	ProviderReply callOnce(ProviderOperation operation, Object payload, Duration timeout);
}
