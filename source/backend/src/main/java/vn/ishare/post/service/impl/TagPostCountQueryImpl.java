package vn.ishare.post.service.impl;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.post.enums.PublishState;
import vn.ishare.topic.service.interfaces.TagPostCountQuery;

@Service
public class TagPostCountQueryImpl implements TagPostCountQuery {

	@PersistenceContext
	private EntityManager entityManager;

	@Override
	@Transactional(readOnly = true)
	public Map<Long, Long> countNonDraftPostsByTagIds(Collection<Long> tagIds) {
		if (tagIds == null || tagIds.isEmpty()) {
			return Map.of();
		}
		List<Object[]> rows = entityManager.createQuery("""
			select pt.tag.id, count(distinct pt.post.id)
			from PostTag pt
			join pt.post p
			where pt.tag.id in :tagIds
			  and p.publishState <> :draftState
			group by pt.tag.id
			""", Object[].class)
			.setParameter("tagIds", tagIds)
			.setParameter("draftState", PublishState.DRAFT)
			.getResultList();

		Map<Long, Long> counts = new HashMap<>(rows.size());
		for (Object[] row : rows) {
			counts.put((Long) row[0], (Long) row[1]);
		}
		return counts;
	}
}
