package vn.ishare.discovery.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.discovery.dto.response.SuggestResult;

public interface EntitySuggestService {

	/** Suggestions for the text the viewer is typing; blank text gives nothing. */
	SuggestResult suggest(CurrentUser viewer, @Nullable String q);
}
