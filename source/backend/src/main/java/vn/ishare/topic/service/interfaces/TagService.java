package vn.ishare.topic.service.interfaces;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.topic.dto.response.ModTagItemView;
import vn.ishare.topic.dto.response.TagView;

public interface TagService {

	Page<ModTagItemView> listForMod(@Nullable String query, Pageable pageable);

	TagView disable(CurrentUser actor, long tagId, @Nullable String reason);

	TagView enable(CurrentUser actor, long tagId, @Nullable String reason);
}
