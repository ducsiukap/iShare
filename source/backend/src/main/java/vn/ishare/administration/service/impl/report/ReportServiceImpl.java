package vn.ishare.administration.service.impl.report;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import vn.ishare.administration.dto.response.ReportReceipt;
import vn.ishare.administration.entity.Report;
import vn.ishare.administration.entity.ReportEvidence;
import vn.ishare.administration.entity.ReportCase;
import vn.ishare.administration.enums.ReportReason;
import vn.ishare.administration.enums.ReportTargetType;
import vn.ishare.administration.repository.report.ReportCaseRepository;
import vn.ishare.administration.repository.report.ReportEvidenceRepository;
import vn.ishare.administration.repository.report.ReportRepository;
import vn.ishare.common.service.interfaces.FileStorage;
import vn.ishare.common.storage.StoredFile;
import vn.ishare.common.storage.UploadPolicy;
import vn.ishare.administration.service.interfaces.report.ReportService;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.response.UserSummary;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.enums.UserRole;
import vn.ishare.user.service.interfaces.UserQueryService;

@Service
public class ReportServiceImpl implements ReportService {

	/** Reasons offered for an account (BR-M08-02). */
	static final Set<ReportReason> USER_REASONS = EnumSet.of(ReportReason.SYSTEMATIC_HARASSMENT, ReportReason.OTHER);
	static final int MAX_PER_HOUR = 10;
	static final int MAX_EVIDENCES = 3;
	/** 5 MB, binary: an image of exactly 5 MB is accepted and one of 5.1 MB is not (BR-M08-03). */
	static final UploadPolicy EVIDENCE_POLICY = new UploadPolicy(5L * 1024 * 1024, UploadPolicy.IMAGE_TYPES);
	private static final Logger LOG = LoggerFactory.getLogger(ReportServiceImpl.class);

	private final ReportCaseRepository cases;
	private final ReportRepository reports;
	private final UserQueryService users;
	private final ReportEvidenceRepository evidenceRows;
	private final FileStorage storage;
	private final TransactionTemplate tx;
	private final Clock clock;

	@PersistenceContext
	private EntityManager em;

	public ReportServiceImpl(ReportCaseRepository cases, ReportRepository reports, ReportEvidenceRepository evidenceRows,
		FileStorage storage, TransactionTemplate tx, UserQueryService users, Clock clock) {
		this.evidenceRows = evidenceRows;
		this.storage = storage;
		this.tx = tx;
		this.cases = cases;
		this.reports = reports;
		this.users = users;
		this.clock = clock;
	}

	/**
	 * Not {@code @Transactional}: images go to storage before the database transaction opens, so no lock is held
	 * during a slow upload; if the transaction fails the stored images are removed again.
	 */
	@Override
	public ReportReceipt submit(CurrentUser reporter, ReportTargetType targetType, long targetId, ReportReason reason,
		@Nullable String description, List<MultipartFile> evidences) {
		if (targetType != ReportTargetType.USER) throw BusinessException.notImplemented("báo cáo loại này");
		if (!USER_REASONS.contains(reason)) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Lý do không áp dụng cho báo cáo tài khoản");
		}
		String text = description == null || description.isBlank() ? null : description.strip();
		if (reason == ReportReason.OTHER && text == null) {
			throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Lý do \"Khác\" cần có mô tả");
		}
		List<MultipartFile> files = evidences.stream().filter(f -> f != null && !f.isEmpty()).toList();
		validateEvidence(files);
		if (targetId == reporter.userId()) throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Bạn không thể báo cáo chính mình");
		UserSummary target = users.findSummary(targetId)
			.filter(u -> u.status() == AccountStatus.ACTIVE || u.status() == AccountStatus.BANNED)
			.filter(u -> u.role() != UserRole.ADMIN)
			.orElseThrow(() -> BusinessException.notFound("tài khoản"));
		Instant now = clock.instant();
		if (reports.countByReporter_IdAndReportedAtAfter(reporter.userId(), now.minus(Duration.ofHours(1))) >= MAX_PER_HOUR) {
			throw new BusinessException(CommonErrorCode.RATE_LIMITED).with("retryAfterSeconds", 3600L);
		}

		List<StoredFile> stored = new ArrayList<>();
		try {
			for (MultipartFile file : files) stored.add(storage.store(file, EVIDENCE_POLICY, "reports/evidence"));
			return tx.execute(status -> write(reporter, target, reason, text, stored, now));
		} catch (RuntimeException failure) {
			for (StoredFile file : stored) {
				try {
					storage.delete(file);
				} catch (RuntimeException cleanup) {
					LOG.warn("evidence image cleanup failed after a rejected report");
				}
			}
			throw failure;
		}
	}

	/** At most 3 images, each JPEG, PNG or WebP and at most 5 MB; checked before anything is stored. */
	private static void validateEvidence(List<MultipartFile> files) {
		if (files.size() > MAX_EVIDENCES) throw new BusinessException(CommonErrorCode.VALIDATION_FAILED, "Tối đa 3 ảnh bằng chứng");
		for (MultipartFile file : files) {
			String type = file.getContentType() == null ? "" : file.getContentType().toLowerCase(java.util.Locale.ROOT);
			if (!EVIDENCE_POLICY.contentTypes().contains(type)) throw new BusinessException(CommonErrorCode.UNSUPPORTED_MEDIA_TYPE);
			if (file.getSize() > EVIDENCE_POLICY.maxBytes()) throw new BusinessException(CommonErrorCode.PAYLOAD_TOO_LARGE);
		}
	}

	private ReportReceipt write(CurrentUser reporter, UserSummary target, ReportReason reason, @Nullable String text,
		List<StoredFile> stored, Instant now) {
		// There is no row to lock before the first case exists, so serialize per reported account.
		em.createNativeQuery("select pg_advisory_xact_lock(:key)").setParameter("key", 7_000_000_000L + target.userId()).getSingleResult();
		ReportCase reportCase = cases.findOpenOnUserForUpdate(target.userId()).orElse(null);
		if (reportCase == null) {
			reportCase = cases.save(ReportCase.openOnUser(em.getReference(User.class, target.userId()), now));
		} else if (reports.existsByReportCase_IdAndReporter_Id(reportCase.getId(), reporter.userId())) {
			throw new BusinessException(CommonErrorCode.CONFLICT, "Bạn đã báo cáo tài khoản này và vụ đang được xử lý");
		}
		Report report = reports.save(Report.submit(reason, text, now, reportCase, em.getReference(User.class, reporter.userId())));
		for (StoredFile file : stored) evidenceRows.save(ReportEvidence.of(file.url(), report));
		return new ReportReceipt(report.getId(), reportCase.getId());
	}
}
