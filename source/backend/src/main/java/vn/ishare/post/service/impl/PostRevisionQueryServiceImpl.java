package vn.ishare.post.service.impl;

import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.util.pagination.Cursors;
import vn.ishare.post.dto.response.AuthorView;
import vn.ishare.post.dto.response.RevisionPage;
import vn.ishare.post.dto.response.RevisionView;
import vn.ishare.post.entity.Post;
import vn.ishare.post.entity.PostRevision;
import vn.ishare.post.repository.PostRevisionRepository;
import vn.ishare.post.service.interfaces.PostQueryService;
import vn.ishare.post.service.interfaces.PostQueryService.PostReadSnapshot;
import vn.ishare.post.service.interfaces.PostRevisionQueryService;

@Service
public class PostRevisionQueryServiceImpl implements PostRevisionQueryService {

	private static final int DEFAULT_LIMIT = 20;
	private static final int MAX_LIMIT = 50;

	private final PostQueryService postQueryService;
	private final PostRevisionRepository revisionRepo;
	private final PostAuthorPresenter authorPresenter;

	public PostRevisionQueryServiceImpl(
		PostQueryService postQueryService,
		PostRevisionRepository revisionRepo,
		PostAuthorPresenter authorPresenter) {
		this.postQueryService = postQueryService;
		this.revisionRepo = revisionRepo;
		this.authorPresenter = authorPresenter;
	}

	@Override
	@Transactional(readOnly = true)
	public RevisionPage listRevisions(
		long postId,
		@Nullable CurrentUser viewer,
		@Nullable String cursor,
		@Nullable Integer limit) {
		int pageSize = resolveLimit(limit);
		Cursors.Position position = cursor != null && !cursor.isBlank()
			? Cursors.decode(cursor)
			: null;

		PostReadSnapshot snapshot = postQueryService.requireNormalRead(postId, viewer);
		Post post = snapshot.post();

		PageRequest pageable = PageRequest.of(0, pageSize + 1);
		List<PostRevision> rows = position == null
			? revisionRepo.findFirstPage(postId, pageable)
			: revisionRepo.findNextPage(postId, position.time(), position.id(), pageable);

		boolean hasMore = rows.size() > pageSize;
		List<PostRevision> pageRows = hasMore ? rows.subList(0, pageSize) : rows;
		AuthorView editor = authorPresenter.present(post, viewer, snapshot.canRevealAnonymous());

		List<RevisionView> items = pageRows.stream()
			.map(rev -> new RevisionView(
				rev.getId() != null ? rev.getId() : 0L,
				rev.getTitle(),
				rev.getContent(),
				rev.getEditedAt(),
				editor))
			.toList();

		String nextCursor = null;
		if (hasMore && !pageRows.isEmpty()) {
			PostRevision last = pageRows.get(pageRows.size() - 1);
			if (last.getId() != null) {
				nextCursor = Cursors.encode(last.getEditedAt(), last.getId());
			}
		}
		return new RevisionPage(items, nextCursor);
	}

	private static int resolveLimit(@Nullable Integer limit) {
		if (limit == null) {
			return DEFAULT_LIMIT;
		}
		if (limit < 1 || limit > MAX_LIMIT) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Giới hạn phân trang phải từ 1 đến 50");
		}
		return limit;
	}
}
