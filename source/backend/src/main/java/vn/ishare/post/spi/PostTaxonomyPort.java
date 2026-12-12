package vn.ishare.post.spi;

import java.util.List;

/** SPI for reading and attaching post taxonomy (Topics & Tags) owned by the topic module. */
public interface PostTaxonomyPort {

	TaxonomyView forPost(long postId);

	record TaxonomyView(List<TopicRef> topics, List<TagRef> tags) {
		public static TaxonomyView empty() {
			return new TaxonomyView(List.of(), List.of());
		}
	}

	record TopicRef(long id, String name, String slug) {}

	record TagRef(long id, String name, String slug) {}
}
