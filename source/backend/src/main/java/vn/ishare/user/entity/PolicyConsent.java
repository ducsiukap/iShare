package vn.ishare.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.Objects;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import vn.ishare.user.entity.PolicyVersion;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are
 * read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case
 * transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "policy_consents", uniqueConstraints = @UniqueConstraint(name = "uk_policy_consent_user_version", columnNames = {
		"user_id", "policy_version_id" }))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PolicyConsent {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Column(name = "agreed_at", nullable = false, columnDefinition = "timestamptz")
	private Instant agreedAt;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private @Nullable User user;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "policy_version_id", nullable = false)
	private @Nullable PolicyVersion policyVersion;

	public PolicyConsent(
			Instant agreedAt,
			User user,
			PolicyVersion policyVersion) {
		Objects.requireNonNull(agreedAt, "Trường agreedAt không được trống");
		validateUser(user);
		validatePolicyVersion(policyVersion);
		this.agreedAt = agreedAt;
		changeUser(user);
		changePolicyVersion(policyVersion);
	}

	private void validateUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ user không được trống");
		if (value != null)
			value.getPolicyConsents().size();
		if (user != null)
			user.getPolicyConsents().size();
	}

	public boolean referencesUser(@Nullable User value) {
		return sameRow(user, value, User::getId);
	}

	public void changeUser(@Nullable User value) {
		validateUser(value);
		if (sameRow(user, value, User::getId)) {
			if (value != null)
				value.linkPolicyConsents(this);
			return;
		}
		User previous = user;
		user = value;
		if (previous != null)
			previous.unlinkPolicyConsents(this);
		if (value != null)
			value.linkPolicyConsents(this);
	}

	private void validatePolicyVersion(@Nullable PolicyVersion value) {
		Objects.requireNonNull(value, "Quan hệ policyVersion không được trống");
		if (value != null)
			value.getPolicyConsentsByPolicyVersion().size();
		if (policyVersion != null)
			policyVersion.getPolicyConsentsByPolicyVersion().size();
	}

	public boolean referencesPolicyVersion(@Nullable PolicyVersion value) {
		return sameRow(policyVersion, value, PolicyVersion::getId);
	}

	public void changePolicyVersion(@Nullable PolicyVersion value) {
		validatePolicyVersion(value);
		if (sameRow(policyVersion, value, PolicyVersion::getId)) {
			if (value != null)
				value.linkPolicyConsentsByPolicyVersion(this);
			return;
		}
		PolicyVersion previous = policyVersion;
		policyVersion = value;
		if (previous != null)
			previous.unlinkPolicyConsentsByPolicyVersion(this);
		if (value != null)
			value.linkPolicyConsentsByPolicyVersion(this);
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
