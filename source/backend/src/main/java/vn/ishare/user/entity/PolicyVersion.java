package vn.ishare.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.user.entity.PolicyConsent;

/**
 * Relationship changes use the owning-side helpers; inverse collections are
 * read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case
 * transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "policy_versions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PolicyVersion {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "version", nullable = false, columnDefinition = "text")
	private String version;

	@Column(name = "content", nullable = false, columnDefinition = "text")
	private String content;

	@Column(name = "released_at", nullable = false, columnDefinition = "timestamptz")
	private Instant releasedAt;

	@OneToMany(mappedBy = "policyVersion", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<PolicyConsent> policyConsentsByPolicyVersion = new ArrayList<>();

	public PolicyVersion(
			String version,
			String content,
			Instant releasedAt) {
		Objects.requireNonNull(version, "Trường version không được trống");
		Objects.requireNonNull(content, "Trường content không được trống");
		Objects.requireNonNull(releasedAt, "Trường releasedAt không được trống");
		this.version = version;
		this.content = content;
		this.releasedAt = releasedAt;
	}

	public List<PolicyConsent> getPolicyConsentsByPolicyVersion() {
		return Collections.unmodifiableList(policyConsentsByPolicyVersion);
	}

	public void addToPolicyConsentsByPolicyVersion(PolicyConsent value) {
		Objects.requireNonNull(value).changePolicyVersion(this);
	}

	public void removeFromPolicyConsentsByPolicyVersion(PolicyConsent value) {
		Objects.requireNonNull(value);
		if (value.referencesPolicyVersion(this))
			value.changePolicyVersion(null);
	}

	/**
	 * Synchronizes the inverse side only; callers change the owning relationship.
	 */
	public void linkPolicyConsentsByPolicyVersion(PolicyConsent value) {
		Objects.requireNonNull(value);
		if (!value.referencesPolicyVersion(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (policyConsentsByPolicyVersion.stream().noneMatch(item -> sameRow(item, value, PolicyConsent::getId)))
			policyConsentsByPolicyVersion.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkPolicyConsentsByPolicyVersion(PolicyConsent value) {
		Objects.requireNonNull(value);
		if (value.referencesPolicyVersion(this))
			throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (policyConsentsByPolicyVersion.stream()
				.anyMatch(item -> sameRow(item, value, PolicyConsent::getId) && item.referencesPolicyVersion(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		policyConsentsByPolicyVersion.removeIf(item -> sameRow(item, value, PolicyConsent::getId));
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
			Function<T, @Nullable Long> identifier) {
		if (first == second)
			return true;
		if (first == null || second == null)
			return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
