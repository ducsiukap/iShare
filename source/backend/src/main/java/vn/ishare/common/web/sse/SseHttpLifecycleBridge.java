package vn.ishare.common.web.sse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.Nullable;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.async.DeferredResult;
import org.springframework.web.context.request.async.DeferredResultProcessingInterceptor;
import org.springframework.web.context.request.async.WebAsyncUtils;
import org.springframework.web.servlet.AsyncHandlerInterceptor;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Future authenticated stream controller must bind its emitter before returning it to MVC. */
public final class SseHttpLifecycleBridge implements AsyncHandlerInterceptor {
	private static final String ATTRIBUTE = SseHttpLifecycleBridge.class.getName() + ".connection";
	private static final String ASYNC_STARTED = SseHttpLifecycleBridge.class.getName() + ".asyncStarted";
	private final SseConnectionRegistry registry;

	public SseHttpLifecycleBridge(SseConnectionRegistry registry) { this.registry = registry; }

	public void bind(HttpServletRequest request, SseEmitter emitter) {
		if (request.getAttribute(ATTRIBUTE) != null || request.isAsyncStarted()) {
			throw new IllegalStateException("Yêu cầu HTTP đã được gắn với một kết nối SSE hoặc đã bắt đầu async");
		}
		SseConnection connection = registry.bind(emitter);
		request.setAttribute(ATTRIBUTE, connection);
		WebAsyncUtils.getAsyncManager(request).registerDeferredResultInterceptor(ATTRIBUTE,
			new DeferredResultProcessingInterceptor() {
				@Override
				public <T> void postProcess(NativeWebRequest webRequest, DeferredResult<T> result,
					@Nullable Object concurrentResult) {
					registry.transportClosing(connection);
				}

				@Override
				public <T> void afterCompletion(NativeWebRequest webRequest, DeferredResult<T> result) {
					// Also handles complete-before-initialize, which can bypass emitter callback registration.
					registry.transportCompleted(connection);
				}
			});
	}

	@Override
	public void afterConcurrentHandlingStarted(HttpServletRequest request, HttpServletResponse response, Object handler) {
		if (request.getAttribute(ATTRIBUTE) instanceof SseConnection connection) {
			request.setAttribute(ASYNC_STARTED, Boolean.TRUE);
			registry.activate(connection);
		}
	}

	@Override
	public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
		@Nullable Exception exception) {
		// Synchronous controller failure after bind must release the reservation too.
		if (!Boolean.TRUE.equals(request.getAttribute(ASYNC_STARTED)) && !request.isAsyncStarted()
			&& request.getAttribute(ATTRIBUTE) instanceof SseConnection connection) {
			registry.transportCompleted(connection);
		}
	}
}
