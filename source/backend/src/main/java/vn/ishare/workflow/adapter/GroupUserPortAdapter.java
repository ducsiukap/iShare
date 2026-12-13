package vn.ishare.workflow.adapter;

import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.spi.GroupUserPort;
import vn.ishare.user.dto.response.ViewerContext;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.Destination;
import vn.ishare.user.repository.UserRepository;
import vn.ishare.user.service.interfaces.ViewerAccessService;

@Component
@Primary
public class GroupUserPortAdapter implements GroupUserPort {

	private final ViewerAccessService viewerAccess;
	private final UserRepository userRepo;

	public GroupUserPortAdapter(ViewerAccessService viewerAccess, UserRepository userRepo) {
		this.viewerAccess = viewerAccess;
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
				.orElseThrow(() -> new BusinessException(CommonErrorCode.CONFLICT, "Người dùng không tồn tại")))
			.toList();
	}
}
