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
import org.hibernate.annotations.Immutable;
import vn.ishare.common.enums.ModerationActionType;

/**
 * Scalar-only staged audit mapping. FK associations are intentionally deferred under QU-13.
 * The staged command contract accepts scalars only; identity/target audit information is unavailable.
 * Creation preserves reason verbatim; no update API is provided.
 */
@Entity
@Table(name = "moderation_logs")
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ModerationLog {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "action_type", nullable = false, length = 30, updatable = false)
	private ModerationActionType actionType;

	@Column(name = "reason", nullable = false, columnDefinition = "text", updatable = false)
	private String reason;

	@Column(name = "created_at", nullable = false, columnDefinition = "timestamptz", updatable = false)
	private Instant createdAt;

	@Column(name = "is_by_ai", nullable = false, updatable = false)
	private boolean byAi;

	public ModerationLog(ModerationActionType actionType, String reason, Instant createdAt, boolean byAi) {
		this.actionType = Objects.requireNonNull(actionType, "Loại thao tác nhật ký không được trống");
		this.createdAt = Objects.requireNonNull(createdAt, "Thời điểm nhật ký không được trống");
		if (reason == null || reason.isBlank()) {
			throw new IllegalArgumentException("Nhật ký kiểm duyệt phải có lý do");
		}
		this.reason = reason;
		this.byAi = byAi;
	}
}
