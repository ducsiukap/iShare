package vn.ishare.common.entity;

import java.time.Instant;
import java.util.Objects;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.hibernate.annotations.Immutable;
import vn.ishare.common.enums.AdminActionType;

/**
 * Scalar-only staged audit mapping. FK associations are intentionally deferred under QU-13.
 * The staged command contract accepts scalars only; identity/target audit information is unavailable.
 * Creation preserves reason verbatim; no update API is provided.
 */
@Entity
@Table(name = "admin_logs")
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdminLog {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "action_type", nullable = false, length = 30, updatable = false)
	private AdminActionType actionType;

	@Column(name = "reason", nullable = true, columnDefinition = "text", updatable = false)
	private @Nullable String reason;

	@Column(name = "created_at", nullable = false, columnDefinition = "timestamptz", updatable = false)
	private Instant createdAt;

	@Column(name = "is_by_system", nullable = false, updatable = false)
	private boolean bySystem;

	public AdminLog(AdminActionType actionType, @Nullable String reason, Instant createdAt, boolean bySystem) {
		this.actionType = Objects.requireNonNull(actionType, "Loại thao tác nhật ký không được trống");
		this.createdAt = Objects.requireNonNull(createdAt, "Thời điểm nhật ký không được trống");
		if (bySystem != (actionType == AdminActionType.REVOKE_MOD_ON_BAN)) {
			throw new IllegalArgumentException("Cờ hệ thống không phù hợp với thao tác nhật ký");
		}
		this.reason = reason;
		this.bySystem = bySystem;
	}
}
