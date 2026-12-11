package vn.ishare.common.config;

import io.micrometer.core.instrument.FunctionCounter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.binder.MeterBinder;
import java.time.Clock;
import java.util.Locale;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tools.jackson.databind.ObjectMapper;
import vn.ishare.common.config.properties.SseProperties;
import vn.ishare.common.web.sse.SseConnectionRegistry;
import vn.ishare.common.web.sse.SseConnectionState;
import vn.ishare.common.web.sse.SseDeliveryDispatcher;
import vn.ishare.common.web.sse.SseFrameEncoder;
import vn.ishare.common.web.sse.SseHttpLifecycleBridge;
import vn.ishare.common.web.sse.SseLifecycle;
import vn.ishare.common.web.sse.SseMetrics;

/** One-instance bounded SSE transport. No authenticated endpoint is opened by this configuration. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SseProperties.class)
public class SseConfiguration {
	@Bean
	SseFrameEncoder sseFrameEncoder(ObjectMapper mapper, SseProperties properties) {
		return new SseFrameEncoder(mapper, properties);
	}

	@Bean(destroyMethod = "close")
	SseDeliveryDispatcher sseDeliveryDispatcher(SseProperties properties, Clock clock, SseMetrics metrics) {
		return new SseDeliveryDispatcher(properties, clock, metrics);
	}

	@Bean
	SseConnectionRegistry sseConnectionRegistry(SseProperties properties, Clock clock, SseDeliveryDispatcher dispatcher,
		SseMetrics metrics,org.springframework.beans.factory.ObjectProvider<vn.ishare.common.security.SessionStreamAccess> access) {
        var registry=new SseConnectionRegistry(properties,clock,dispatcher,metrics);registry.configureSessionAccess(access.getIfAvailable(()->keys->java.util.Set.of()));return registry;
	}

	@Bean
	SseMetrics sseMetrics() { return new SseMetrics(); }

	@Bean(destroyMethod = "close")
	SseLifecycle sseLifecycle(SseConnectionRegistry registry, SseDeliveryDispatcher dispatcher, SseProperties properties) {
		return new SseLifecycle(registry, dispatcher, properties);
	}

	@Bean
	MeterBinder sseMeterBinder(SseConnectionRegistry registry, SseDeliveryDispatcher dispatcher, SseMetrics metrics) {
		return meters -> {
			for (SseConnectionState state : SseConnectionState.values()) {
				if (state == SseConnectionState.CLOSED) continue;
				Gauge.builder("ishare.sse.connections", registry, value -> value.connectionCount(state))
					.tag("state", state.name().toLowerCase(Locale.ROOT)).register(meters);
			}
			Gauge.builder("ishare.sse.workers.active", dispatcher, SseDeliveryDispatcher::activeWorkerCount).register(meters);
			Gauge.builder("ishare.sse.dispatch.queued", dispatcher, SseDeliveryDispatcher::queuedConnectionCount).register(meters);
			FunctionCounter.builder("ishare.sse.send.failures", metrics, SseMetrics::failedSendCount).register(meters);
			FunctionCounter.builder("ishare.sse.queue.overflows", metrics, SseMetrics::queueOverflowCount).register(meters);
		};
	}

	@Bean
	SseHttpLifecycleBridge sseHttpLifecycleBridge(SseConnectionRegistry registry) {
		return new SseHttpLifecycleBridge(registry);
	}

	@Bean
	WebMvcConfigurer sseLifecycleConfigurer(SseHttpLifecycleBridge bridge) {
		return new WebMvcConfigurer() {
			@Override
			public void addInterceptors(InterceptorRegistry registry) {
				// No endpoint is opened here. Requests without a server-bound emitter are unaffected.
				registry.addInterceptor(bridge);
			}
		};
	}
}
