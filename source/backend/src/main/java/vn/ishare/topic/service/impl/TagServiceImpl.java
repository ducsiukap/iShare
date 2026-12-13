package vn.ishare.topic.service.impl;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.dto.audit.AdminEntry;
import vn.ishare.common.dto.audit.ModerationEntry;
import vn.ishare.common.enums.AdminActionType;
import vn.ishare.common.enums.ModerationActionType;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.service.interfaces.AuditCommandService;
import vn.ishare.topic.dto.response.ModTagItemView;
import vn.ishare.topic.dto.response.TagView;
import vn.ishare.topic.entity.Tag;
import vn.ishare.topic.enums.TagStatus;
import vn.ishare.topic.repository.TagRepository;
import vn.ishare.topic.service.interfaces.TagPostCountQuery;
import vn.ishare.topic.service.interfaces.TagService;
import vn.ishare.user.dto.response.ViewerContext;
import vn.ishare.user.enums.UserRole;
import vn.ishare.user.service.interfaces.ViewerAccessService;

@Service
public class TagServiceImpl implements TagService {

	private final TagRepository tagRepository;
	private final TagPostCountQuery tagPostCountQuery;
	private final AuditCommandService auditCommandService;
	private final ViewerAccessService viewerAccessService;

	public TagServiceImpl(
		TagRepository tagRepository,
		TagPostCountQuery tagPostCountQuery,
		AuditCommandService auditCommandService,
		ViewerAccessService viewerAccessService) {
		this.tagRepository = tagRepository;
		this.tagPostCountQuery = tagPostCountQuery;
		this.auditCommandService = auditCommandService;
		this.viewerAccessService = viewerAccessService;
	}

	@Override
	@Transactional(readOnly = true)
	public Page<ModTagItemView> listForMod(@Nullable String query, Pageable pageable) {
		String normalizedQuery = normalizeQuery(query);
		Page<Tag> tagPage = normalizedQuery == null
			? tagRepository.findAll(pageable)
			: tagRepository.searchForMod(escapeLike(normalizedQuery), pageable);
		if (tagPage.isEmpty()) {
			return Page.empty(pageable);
		}
		List<Long> tagIds = tagPage.getContent().stream()
			.map(Tag::getId)
			.filter(Objects::nonNull)
			.toList();
		Map<Long, Long> counts = tagIds.isEmpty()
			? Map.of()
			: tagPostCountQuery.countNonDraftPostsByTagIds(tagIds);
		return tagPage.map(tag -> {
			long id = Objects.requireNonNull(tag.getId());
			return new ModTagItemView(id, tag.getName(), tag.getStatus(), counts.getOrDefault(id, 0L));
		});
	}

	@Override
	@Transactional
	public TagView disable(CurrentUser actor, long tagId, @Nullable String reason) {
		return changeTagStatus(actor, tagId, TagStatus.DISABLED, reason);
	}

	@Override
	@Transactional
	public TagView enable(CurrentUser actor, long tagId, @Nullable String reason) {
		return changeTagStatus(actor, tagId, TagStatus.ACTIVE, reason);
	}

	private TagView changeTagStatus(CurrentUser actor, long tagId, TagStatus targetStatus, @Nullable String reason) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		UserRole currentRole = resolveModeratorOrAdminRole(actor);
		String normalizedReason = normalizeReason(reason);

		Tag tag = tagRepository.findByIdForUpdate(tagId)
			.orElseThrow(() -> new BusinessException(CommonErrorCode.NOT_FOUND, "Tag không tồn tại"));
		long resolvedTagId = tag.getId() != null ? tag.getId() : tagId;

		boolean changed = tag.changeStatus(targetStatus);
		if (!changed) {
			return new TagView(resolvedTagId, tag.getName(), tag.getStatus());
		}

		ModerationActionType modAction = targetStatus == TagStatus.DISABLED
			? ModerationActionType.DISABLE_TAG
			: ModerationActionType.ENABLE_TAG;
		auditCommandService.moderation(ModerationEntry.builder()
			.actionType(modAction)
			.reason(normalizedReason != null ? normalizedReason : "")
			.byAi(false)
			.actorId(actor.userId())
			.tagId(resolvedTagId)
			.build());

		if (currentRole == UserRole.ADMIN) {
			AdminActionType adminAction = targetStatus == TagStatus.DISABLED
				? AdminActionType.DISABLE_TAG
				: AdminActionType.ENABLE_TAG;
			auditCommandService.admin(AdminEntry.builder()
				.actionType(adminAction)
				.reason(normalizedReason)
				.bySystem(false)
				.actorId(actor.userId())
				.tagId(resolvedTagId)
				.build());
		}

		return new TagView(resolvedTagId, tag.getName(), tag.getStatus());
	}

	private UserRole resolveModeratorOrAdminRole(CurrentUser actor) {
		ViewerContext viewer = viewerAccessService.resolveViewer(Optional.of(actor));
		if (viewer == null || viewer.role() == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		UserRole role = viewer.role();
		if (role != UserRole.MODERATOR && role != UserRole.ADMIN) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED);
		}
		return role;
	}

	static @Nullable String normalizeQuery(@Nullable String raw) {
		if (raw == null) {
			return null;
		}
		String trimmed = raw.trim();
		while (trimmed.startsWith("#")) {
			trimmed = trimmed.substring(1).trim();
		}
		if (trimmed.isEmpty()) {
			return null;
		}
		return trimmed.toLowerCase(Locale.ROOT);
	}

	/** `%` and `_` typed by the moderator are text, not wildcards; `!` is the escape character of the query. */
	static String escapeLike(String normalized) {
		return normalized.replace("!", "!!").replace("%", "!%").replace("_", "!_");
	}

	static @Nullable String normalizeReason(@Nullable String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		return raw.trim();
	}
}
