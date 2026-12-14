package vn.ishare.post.spi;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** SPI for reading post taxonomy owned by the topic module. */
public interface PostTaxonomyPort {

	TaxonomyView forPost(long postId);

	default Map<Long, TaxonomyView> forPosts(Collection<Long> postIds) {
		Map<Long, TaxonomyView> views = new HashMap<>();
		for (long postId : postIds) {
			views.put(postId, forPost(postId));
		}
		return views;
	}

	record TaxonomyView(List<TopicRef> topics, List<TagRef> tags) {
		public static TaxonomyView empty() {
			return new TaxonomyView(List.of(), List.of());
		}
	}

	record TopicRef(long id, String name) {}

	record TagRef(long id, String name) {}
}
