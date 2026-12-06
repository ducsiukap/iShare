package vn.ishare.common.mapper;

import jakarta.persistence.EntityManager;
import org.hibernate.proxy.HibernateProxy;
import org.jspecify.annotations.Nullable;
import org.mapstruct.Named;
import org.springframework.stereotype.Component;
import vn.ishare.administration.entity.Appeal;
import vn.ishare.administration.entity.Banner;
import vn.ishare.administration.entity.ReportCase;
import vn.ishare.common.entity.ConfigSwitch;
import vn.ishare.group.entity.Group;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;
import vn.ishare.topic.entity.Tag;
import vn.ishare.topic.entity.Topic;
import vn.ishare.user.entity.User;

/** Reference conversion only: no existence lookup, authorization, cascade or transaction boundary. */
@Component
public class AuditReferenceMapper {
	private final EntityManager entityManager;

	public AuditReferenceMapper(EntityManager entityManager) {
		this.entityManager = entityManager;
	}

	@Named("appealReference")
	public @Nullable Appeal appealReference(@Nullable Long id) {
		return reference(Appeal.class, id);
	}

	@Named("bannerReference")
	public @Nullable Banner bannerReference(@Nullable Long id) {
		return reference(Banner.class, id);
	}

	@Named("reportCaseReference")
	public @Nullable ReportCase reportCaseReference(@Nullable Long id) {
		return reference(ReportCase.class, id);
	}

	@Named("configSwitchReference")
	public @Nullable ConfigSwitch configSwitchReference(@Nullable Long id) {
		return reference(ConfigSwitch.class, id);
	}

	@Named("groupReference")
	public @Nullable Group groupReference(@Nullable Long id) {
		return reference(Group.class, id);
	}

	@Named("commentReference")
	public @Nullable Comment commentReference(@Nullable Long id) {
		return reference(Comment.class, id);
	}

	@Named("postReference")
	public @Nullable Post postReference(@Nullable Long id) {
		return reference(Post.class, id);
	}

	@Named("tagReference")
	public @Nullable Tag tagReference(@Nullable Long id) {
		return reference(Tag.class, id);
	}

	@Named("topicReference")
	public @Nullable Topic topicReference(@Nullable Long id) {
		return reference(Topic.class, id);
	}

	@Named("userReference")
	public @Nullable User userReference(@Nullable Long id) {
		return reference(User.class, id);
	}

	@Named("auditReferenceId")
	public @Nullable Long identifier(@Nullable Object reference) {
		if (reference == null) return null;
		Object id = reference instanceof HibernateProxy proxy
			? proxy.getHibernateLazyInitializer().getInternalIdentifier()
			: entityManager.getEntityManagerFactory().getPersistenceUnitUtil().getIdentifier(reference);
		if (!(id instanceof Long value) || value <= 0) {
			throw new IllegalArgumentException("Tham chiếu nhật ký phải có ID hợp lệ");
		}
		return value;
	}

	private <T> @Nullable T reference(Class<T> type, @Nullable Long id) {
		if (id == null) return null;
		if (id <= 0) throw new IllegalArgumentException("ID tham chiếu nhật ký phải là số dương");
		return entityManager.getReference(type, id);
	}
}
