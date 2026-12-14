package vn.ishare.workflow.adapter;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import vn.ishare.post.spi.PostTaxonomyPort;
import vn.ishare.topic.service.interfaces.TopicDiscoveryQueryService;

@Component
@Primary
public class PostTaxonomyPortAdapter implements PostTaxonomyPort {

	private final TopicDiscoveryQueryService taxonomy;

	public PostTaxonomyPortAdapter(TopicDiscoveryQueryService taxonomy) {
		this.taxonomy = taxonomy;
	}

	@Override
	public TaxonomyView forPost(long postId) {
		return forPosts(List.of(postId)).getOrDefault(postId, TaxonomyView.empty());
	}

	@Override
	public Map<Long, TaxonomyView> forPosts(Collection<Long> postIds) {
		var topicsByPost = taxonomy.findTopicsForPosts(postIds);
		var tagsByPost = taxonomy.findTagsForPosts(postIds);
		Map<Long, TaxonomyView> views = new HashMap<>();
		for (long postId : postIds) {
			var topics = topicsByPost.getOrDefault(postId, List.of()).stream()
				.map(topic -> new TopicRef(topic.id(), topic.name()))
				.toList();
			var tags = tagsByPost.getOrDefault(postId, List.of()).stream()
				.map(tag -> new TagRef(tag.id(), tag.name()))
				.toList();
			views.put(postId, new TaxonomyView(topics, tags));
		}
		return Map.copyOf(views);
	}
}
