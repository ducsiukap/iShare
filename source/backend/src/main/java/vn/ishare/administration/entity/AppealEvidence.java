package vn.ishare.administration.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.administration.entity.Appeal;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "appeal_evidences")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AppealEvidence {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "image", nullable = false, columnDefinition = "text")
	private String image;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "appeal_id", nullable = false)
	private @Nullable Appeal appeal;

	public AppealEvidence(
		String image,
		Appeal appeal) {
		Objects.requireNonNull(image, "Trường image không được trống");
		validateAppeal(appeal);
		this.image = image;
		changeAppeal(appeal);
	}

	private void validateAppeal(@Nullable Appeal value) {
		Objects.requireNonNull(value, "Quan hệ appeal không được trống");
		if (value != null) value.getEvidences().size();
		if (appeal != null) appeal.getEvidences().size();
	}

	public boolean referencesAppeal(@Nullable Appeal value) {
		return sameRow(appeal, value, Appeal::getId);
	}

	public void changeAppeal(@Nullable Appeal value) {
		validateAppeal(value);
		if (sameRow(appeal, value, Appeal::getId)) {
			if (value != null) value.linkEvidences(this);
			return;
		}
		Appeal previous = appeal;
		appeal = value;
		if (previous != null) previous.unlinkEvidences(this);
		if (value != null) value.linkEvidences(this);
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
