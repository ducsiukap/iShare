package vn.ishare.administration.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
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
import vn.ishare.administration.entity.Appeal;
import vn.ishare.administration.entity.ReportCase;
import vn.ishare.administration.enums.BanKind;
import vn.ishare.administration.enums.BanStatus;
import vn.ishare.notification.entity.Notification;
import vn.ishare.user.entity.User;

/**
 * Relationship changes use the owning-side helpers; inverse collections are read-only views.
 * Helpers can initialize lazy associations and must run in the owning use case transaction.
 * Database mapping and SQL behavior still require PostgreSQL acceptance.
 */
@Entity
@Table(name = "bans")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Ban {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id", nullable = false)
	private @Nullable Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "kind", nullable = false, length = 30)
	private BanKind kind;

	@Column(name = "duration", nullable = true)
	private @Nullable Integer duration;

	@Column(name = "started_at", nullable = false, columnDefinition = "timestamptz")
	private Instant startedAt;

	@Column(name = "reason", nullable = false, columnDefinition = "text")
	private String reason;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private BanStatus status;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "report_case_id", nullable = false)
	private @Nullable ReportCase reportCase;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "banned_user_id", nullable = false)
	private @Nullable User bannedUser;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "banned_by_id", nullable = false)
	private @Nullable User bannedBy;

	@OneToMany(mappedBy = "ban", fetch = FetchType.LAZY)
	@Getter(AccessLevel.NONE)
	private List<Notification> notificationsByBan = new ArrayList<>();

	@OneToOne(mappedBy = "ban", fetch = FetchType.LAZY)
	private @Nullable Appeal appealByBan;

	public Ban(
		BanKind kind,
		@Nullable Integer duration,
		Instant startedAt,
		String reason,
		BanStatus status,
		ReportCase reportCase,
		User bannedUser,
		User bannedBy) {
		Objects.requireNonNull(kind, "Trường kind không được trống");
		Objects.requireNonNull(startedAt, "Trường startedAt không được trống");
		Objects.requireNonNull(reason, "Trường reason không được trống");
		Objects.requireNonNull(status, "Trường status không được trống");
		validateReportCase(reportCase);
		validateBannedUser(bannedUser);
		validateBannedBy(bannedBy);
		this.kind = kind;
		this.duration = duration;
		this.startedAt = startedAt;
		this.reason = reason;
		this.status = status;
		changeReportCase(reportCase);
		changeBannedUser(bannedUser);
		changeBannedBy(bannedBy);
	}

	/** An active ban; {@code durationDays} is null for a permanent one. */
	public static Ban issue(BanKind kind, @Nullable Integer durationDays, String reason, Instant startedAt, ReportCase reportCase, User bannedUser, User bannedBy) {
		Objects.requireNonNull(kind, "Trường kind không được trống");
		Objects.requireNonNull(reason, "Trường reason không được trống");
		Objects.requireNonNull(startedAt, "Trường startedAt không được trống");
		Objects.requireNonNull(reportCase, "Quan hệ reportCase không được trống");
		Objects.requireNonNull(bannedUser, "Quan hệ bannedUser không được trống");
		Objects.requireNonNull(bannedBy, "Quan hệ bannedBy không được trống");
		if ((kind == BanKind.TEMPORARY) == (durationDays == null)) {
			throw new IllegalArgumentException("Ban tạm thời cần số ngày, ban vĩnh viễn không có số ngày");
		}
		Ban value = new Ban();
		value.kind = kind;
		value.duration = durationDays;
		value.startedAt = startedAt;
		value.reason = reason;
		value.status = BanStatus.ACTIVE;
		value.reportCase = reportCase;
		value.bannedUser = bannedUser;
		value.bannedBy = bannedBy;
		return value;
	}

	/** The term ran out; only an active ban can. */
	public boolean expire() {
		if (status != BanStatus.ACTIVE) return false;
		status = BanStatus.EXPIRED;
		return true;
	}

	private void validateReportCase(@Nullable ReportCase value) {
		Objects.requireNonNull(value, "Quan hệ reportCase không được trống");
		if (value != null) value.getBansByReportCase().size();
		if (reportCase != null) reportCase.getBansByReportCase().size();
	}

	public boolean referencesReportCase(@Nullable ReportCase value) {
		return sameRow(reportCase, value, ReportCase::getId);
	}

	public void changeReportCase(@Nullable ReportCase value) {
		validateReportCase(value);
		if (sameRow(reportCase, value, ReportCase::getId)) {
			if (value != null) value.linkBansByReportCase(this);
			return;
		}
		ReportCase previous = reportCase;
		reportCase = value;
		if (previous != null) previous.unlinkBansByReportCase(this);
		if (value != null) value.linkBansByReportCase(this);
	}

	private void validateBannedUser(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ bannedUser không được trống");
		if (value != null) value.getBansByBannedUser().size();
		if (bannedUser != null) bannedUser.getBansByBannedUser().size();
	}

	public boolean referencesBannedUser(@Nullable User value) {
		return sameRow(bannedUser, value, User::getId);
	}

	public void changeBannedUser(@Nullable User value) {
		validateBannedUser(value);
		if (sameRow(bannedUser, value, User::getId)) {
			if (value != null) value.linkBansByBannedUser(this);
			return;
		}
		User previous = bannedUser;
		bannedUser = value;
		if (previous != null) previous.unlinkBansByBannedUser(this);
		if (value != null) value.linkBansByBannedUser(this);
	}

	private void validateBannedBy(@Nullable User value) {
		Objects.requireNonNull(value, "Quan hệ bannedBy không được trống");
		if (value != null) value.getBansByBannedBy().size();
		if (bannedBy != null) bannedBy.getBansByBannedBy().size();
	}

	public boolean referencesBannedBy(@Nullable User value) {
		return sameRow(bannedBy, value, User::getId);
	}

	public void changeBannedBy(@Nullable User value) {
		validateBannedBy(value);
		if (sameRow(bannedBy, value, User::getId)) {
			if (value != null) value.linkBansByBannedBy(this);
			return;
		}
		User previous = bannedBy;
		bannedBy = value;
		if (previous != null) previous.unlinkBansByBannedBy(this);
		if (value != null) value.linkBansByBannedBy(this);
	}

	public List<Notification> getNotificationsByBan() {
		return Collections.unmodifiableList(notificationsByBan);
	}

	public void addToNotificationsByBan(Notification value) {
		Objects.requireNonNull(value).changeBan(this);
	}

	public void removeFromNotificationsByBan(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesBan(this)) value.changeBan(null);
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkNotificationsByBan(Notification value) {
		Objects.requireNonNull(value);
		if (!value.referencesBan(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationsByBan.stream().noneMatch(item -> sameRow(item, value, Notification::getId))) notificationsByBan.add(value);
	}

	/** Removes inverse entries only after their owner has moved or detached. */
	public void unlinkNotificationsByBan(Notification value) {
		Objects.requireNonNull(value);
		if (value.referencesBan(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (notificationsByBan.stream().anyMatch(item -> sameRow(item, value, Notification::getId) && item.referencesBan(this)))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		notificationsByBan.removeIf(item -> sameRow(item, value, Notification::getId));
	}

	public void changeAppealByBan(@Nullable Appeal value) {
		if (value != null) {
			value.changeBan(this);
		} else if (appealByBan != null) {
			appealByBan.changeBan(null);
		}
	}

	/** Synchronizes the inverse side only; callers change the owning relationship. */
	public void linkAppealByBan(Appeal value) {
		Objects.requireNonNull(value);
		if (!value.referencesBan(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (appealByBan != null && !sameRow(appealByBan, value, Appeal::getId))
			throw new IllegalStateException("Quan hệ appealByBan đã có đối tượng khác");
		appealByBan = value;
	}

	/** Clears an inverse reference only after its owner has moved or detached. */
	public void unlinkAppealByBan(Appeal value) {
		Objects.requireNonNull(value);
		if (value.referencesBan(this)) throw new IllegalStateException("Phải cập nhật phía sở hữu trước");
		if (appealByBan != null && sameRow(appealByBan, value, Appeal::getId) && appealByBan.referencesBan(this))
			throw new IllegalStateException("Đối tượng hiện tại vẫn đang giữ quan hệ");
		if (sameRow(appealByBan, value, Appeal::getId)) appealByBan = null;
	}

	private static <T> boolean sameRow(@Nullable T first, @Nullable T second,
		Function<T, @Nullable Long> identifier) {
		if (first == second) return true;
		if (first == null || second == null) return false;
		Long firstId = identifier.apply(first);
		return firstId != null && firstId.equals(identifier.apply(second));
	}
}
