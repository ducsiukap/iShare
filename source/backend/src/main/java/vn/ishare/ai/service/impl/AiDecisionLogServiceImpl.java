package vn.ishare.ai.service.impl;

import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.ai.dto.AiDecisionView;
import vn.ishare.ai.dto.AiLogEnvelope;
import vn.ishare.ai.dto.AiSubject;
import vn.ishare.ai.dto.LogReceipt;
import vn.ishare.ai.entity.AiDecisionLog;
import vn.ishare.ai.repository.AiDecisionLogRepository;
import vn.ishare.ai.service.interfaces.AiDecisionLogService;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;

@Service
public class AiDecisionLogServiceImpl implements AiDecisionLogService {

	private final AiDecisionLogRepository repository;
	private final EntityManager entityManager;

	public AiDecisionLogServiceImpl(AiDecisionLogRepository repository, EntityManager entityManager) {
		this.repository = Objects.requireNonNull(repository, "repository must not be null");
		this.entityManager = Objects.requireNonNull(entityManager, "entityManager must not be null");
	}

	@Override
	@Transactional(propagation = Propagation.REQUIRED)
	public LogReceipt record(AiLogEnvelope envelope, AiSubject subject) {
		Objects.requireNonNull(envelope, "envelope must not be null");
		Objects.requireNonNull(subject, "subject must not be null");

		Optional<AiDecisionLog> existing = repository.findByLogicalCallId(envelope.logicalCallId());
		if (existing.isPresent()) {
			AiDecisionLog row = existing.get();
			verifyIdempotentMatch(row, envelope, subject);
			return new LogReceipt(row.getId(), envelope.logicalCallId());
		}

		Post postRef = subject.isPost()
			? entityManager.getReference(Post.class, subject.postId())
			: null;
		Comment commentRef = !subject.isPost()
			? entityManager.getReference(Comment.class, subject.commentId())
			: null;

		AiDecisionLog created = AiDecisionLog.create(
			envelope.logicalCallId(),
			envelope.callType(),
			envelope.isSuccess(),
			envelope.rawOutput(),
			envelope.createdAt(),
			envelope.scoreBand(),
			postRef,
			commentRef
		);
		AiDecisionLog saved = repository.saveAndFlush(created);
		return new LogReceipt(saved.getId(), envelope.logicalCallId());
	}

	@Override
	@Transactional(readOnly = true)
	public List<AiDecisionView> decisionsFor(AiSubject subject) {
		Objects.requireNonNull(subject, "subject must not be null");
		List<AiDecisionLog> rows = subject.isPost()
			? repository.findByPostIdOrderByCreatedAtAscIdAsc(subject.postId())
			: repository.findByCommentIdOrderByCreatedAtAscIdAsc(subject.commentId());

		return rows.stream()
			.map(row -> new AiDecisionView(
				row.getId(),
				row.getCallType(),
				row.isSuccess(),
				row.getRawOutput(),
				row.getScoreBand(),
				row.getCreatedAt()
			))
			.toList();
	}

	private static void verifyIdempotentMatch(
		AiDecisionLog existing,
		AiLogEnvelope envelope,
		AiSubject subject
	) {
		boolean subjectMatches = subject.isPost()
			? existing.getPost() != null
				&& Objects.equals(existing.getPost().getId(), subject.postId())
				&& existing.getComment() == null
			: existing.getComment() != null
				&& Objects.equals(existing.getComment().getId(), subject.commentId())
				&& existing.getPost() == null;

		if (!subjectMatches
			|| existing.getCallType() != envelope.callType()
			|| existing.isSuccess() != envelope.isSuccess()
			|| !Objects.equals(existing.getScoreBand(), envelope.scoreBand())
			|| !Objects.equals(existing.getRawOutput(), envelope.rawOutput())) {
			throw new IllegalStateException(
				"Conflicting AiDecisionLog payload/subject for logicalCallId: " + envelope.logicalCallId()
			);
		}
	}
}
