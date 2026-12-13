package vn.ishare.workflow.adapter;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.spi.GroupUserPort;
import vn.ishare.user.dto.response.UserPresentation;
import vn.ishare.user.dto.response.UserSummary;
import vn.ishare.user.dto.response.ViewerContext;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.enums.Destination;
import vn.ishare.user.repository.UserRepository;
import vn.ishare.user.service.interfaces.UserPresentationService;
import vn.ishare.user.service.interfaces.UserQueryService;
import vn.ishare.user.service.interfaces.ViewerAccessService;

@Component
@Primary
public class GroupUserPortAdapter implements GroupUserPort {

	private final ViewerAccessService viewerAccess;
	private final UserPresentationService presentationService;
	private final UserQueryService userQueryService;
	private final UserRepository userRepo;

	public GroupUserPortAdapter(
		ViewerAccessService viewerAccess,
		UserPresentationService presentationService,
		UserQueryService userQueryService,
		UserRepository userRepo) {
		this.viewerAccess = viewerAccess;
		this.presentationService = presentationService;
		this.userQueryService = userQueryService;
		this.userRepo = userRepo;
	}

	@Override
	public ActorContext requireActiveActor(@Nullable CurrentUser principal) {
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

	@Override
	public Optional<ActorContext> optionalViewer(@Nullable CurrentUser principal) {
		if (principal == null) {
			return Optional.empty();
		}
		ViewerContext ctx = viewerAccess.resolveViewer(Optional.of(principal));
		if (!ctx.authenticated() || ctx.userId() == null || ctx.access() == null || ctx.access().destination() != Destination.APP) {
			return Optional.empty();
		}
		return Optional.of(new ActorContext(ctx.userId(), ctx.role()));
	}

	@Override
	public User lockUser(long userId) {
		return userRepo.findByIdForUpdate(userId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
	}

	@Override
	public List<User> lockUsersAsc(List<Long> userIds) {
		return userIds.stream()
			.distinct()
			.sorted()
			.map(id -> userRepo.findByIdForUpdate(id)
				.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Không tìm thấy người dùng")))
			.toList();
	}

	@Override
	public boolean userExists(long userId) {
		return userRepo.existsById(userId);
	}

	@Override
	public Map<Long, PresentedUser> presentUsers(Set<Long> userIds, @Nullable CurrentUser viewer) {
		if (userIds == null || userIds.isEmpty()) {
			return Map.of();
		}
		ViewerContext viewerCtx = viewerAccess.resolveViewer(Optional.ofNullable(viewer));
		Map<Long, UserPresentation> raw = presentationService.present(
			userIds, viewerCtx, UserPresentationService.Surface.POST);
		Map<Long, UserSummary> summaries = userQueryService.findSummaries(userIds);
		Map<Long, PresentedUser> out = new HashMap<>(raw.size());
		for (Map.Entry<Long, UserPresentation> entry : raw.entrySet()) {
			long uid = entry.getKey();
			UserPresentation p = entry.getValue();
			UserSummary summary = summaries.get(uid);
			boolean activeLike = p.accountStatus() == AccountStatus.ACTIVE && summary != null && summary.username() != null;
			String username = activeLike ? summary.username() : null;
			String profileUrl = username != null ? "/u/" + username : null;
			out.put(uid, new PresentedUser(
				uid, p.accountStatus(), p.displayName(), username, p.avatarUrl(), profileUrl));
		}
		return Map.copyOf(out);
	}
}
