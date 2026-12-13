package vn.ishare.topic.service.interfaces;

import java.util.Collection;
import java.util.Map;

/**
 * Dependency-inversion query port allowing the {@code topic} module (tier 3)
 * to read non-draft post counts per Tag (DD-UI-48) without importing {@code post} entities.
 */
public interface TagPostCountQuery {

	/**
	 * Counts distinct non-draft posts linked to each tag ID, including links on disabled tags (BR-M05-26).
	 */
	Map<Long, Long> countNonDraftPostsByTagIds(Collection<Long> tagIds);
}
