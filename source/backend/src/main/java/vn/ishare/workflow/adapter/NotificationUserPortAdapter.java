package vn.ishare.workflow.adapter;

import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.notification.enums.EmailEventType;
import vn.ishare.notification.spi.NotificationUserPort;
import vn.ishare.user.dto.response.UserPresentation;
import vn.ishare.user.dto.response.ViewerContext;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.enums.Destination;
import vn.ishare.user.repository.UserRepository;
import vn.ishare.user.service.interfaces.UserLifecycleService;
import vn.ishare.user.service.interfaces.UserPresentationService;
import vn.ishare.user.service.interfaces.UserSettingsService;
import vn.ishare.user.service.interfaces.ViewerAccessService;

/**
 * Layer-8 SPI bridge from NotificationUserPort to implemented user services.
 */
@Component
@Primary
public class NotificationUserPortAdapter implements NotificationUserPort {

	private final ViewerAccessService viewerAccess;
	private final UserPresentationService presentation;
	private final UserSettingsService userSettings;
	private final UserLifecycleService userLifecycle;
	private final UserRepository userRepository;
	private final EntityManager em;

	public NotificationUserPortAdapter(
		ViewerAccessService viewerAccess,
		UserPresentationService presentation,
		UserSettingsService userSettings,
		UserLifecycleService userLifecycle,
		UserRepository userRepository,
		EntityManager em) {
		this.viewerAccess = Objects.requireNonNull(viewerAccess);
		this.presentation = Objects.requireNonNull(presentation);
		this.userSettings = Objects.requireNonNull(userSettings);
		this.userLifecycle = Objects.requireNonNull(userLifecycle);
		this.userRepository = Objects.requireNonNull(userRepository);
		this.em = Objects.requireNonNull(em);
	}

	@Override
	public ActorContext requireNotificationReader(@Nullable CurrentUser principal) {
		return requireActiveAppActor(principal);
	}

	@Override
	public ActorContext requireAuthenticated(@Nullable CurrentUser principal) {
		return requireActiveAppActor(principal);
	}

	@Override
	public User lockActorReference(@Nullable CurrentUser principal) {
		ActorContext actor = requireActiveAppActor(principal);
		return userRepository.findByIdForUpdate(actor.userId())
			.orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
	}

	@Override
	public Optional<RecipientDeliveryContext> deliveryContext(long userId) {
		return userRepository.findById(userId)
			.map(user -> new RecipientDeliveryContext(userId, user.getStatus()));
	}

	@Override
	public Map<Long, PublicActor> publicActors(Set<Long> actorIds, @Nullable CurrentUser viewer) {
		if (actorIds == null || actorIds.isEmpty()) {
			return Map.of();
		}
		ViewerContext viewerCtx = viewerAccess.resolveViewer(Optional.ofNullable(viewer));
		Map<Long, UserPresentation> raw = presentation.present(actorIds, viewerCtx, UserPresentationService.Surface.NOTIFICATION);
		Map<Long, PublicActor> out = new HashMap<>(raw.size());
		for (Map.Entry<Long, UserPresentation> entry : raw.entrySet()) {
			UserPresentation item = entry.getValue();
			out.put(entry.getKey(), new PublicActor(
				item.userId(),
				item.displayName(),
				item.avatarUrl(),
				item.accountStatus() == AccountStatus.DELETED,
				item.accountStatus() == AccountStatus.DEACTIVATED
			));
		}
		return Map.copyOf(out);
	}

	@Override
	public Optional<String> deliveryRecipient(
		long userId,
		EmailEventType emailEventType,
		@Nullable Instant lifecycleCycle) {
		if (emailEventType == EmailEventType.DELETION_WARNING) {
			if (lifecycleCycle == null) {
				return Optional.empty();
			}
			return userLifecycle.warningEmailAddress(userId, lifecycleCycle);
		}
		return userSettings.eventEmailAddress(userId);
	}

	private ActorContext requireActiveAppActor(@Nullable CurrentUser principal) {
		if (principal == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		ViewerContext ctx = viewerAccess.resolveViewer(Optional.of(principal));
		if (!ctx.authenticated() || ctx.userId() == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		if (ctx.access() == null || ctx.access().destination() != Destination.APP) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Tài khoản không được phép truy cập");
		}
		return new ActorContext(ctx.userId(), ctx.role());
	}
}
