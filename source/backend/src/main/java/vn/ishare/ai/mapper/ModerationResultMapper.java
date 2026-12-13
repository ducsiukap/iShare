package vn.ishare.ai.mapper;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import vn.ishare.ai.dto.FourScores;
import vn.ishare.ai.dto.ModerationResult;
import vn.ishare.ai.enums.AiViolationCategory;
import vn.ishare.ai.enums.ScoreBand;

/**
 * Parses both OpenAI /moderations JSON and CHAT_JSON 4-score JSON into FourScores
 * and classifies into ScoreBand using strict > tie-break order HARASSMENT -> HATE -> SEXUAL -> VIOLENCE.
 */
@Component
public class ModerationResultMapper {

	private static final double HIGH_THRESHOLD = 0.9;
	private static final double SUSPICIOUS_THRESHOLD = 0.5;

	private final ObjectMapper objectMapper;

	@Autowired
	public ModerationResultMapper() {
		this(new ObjectMapper());
	}

	public ModerationResultMapper(ObjectMapper objectMapper) {
		this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
	}

	public FourScores parse(String raw) {
		if (raw == null || raw.isBlank()) {
			throw new IllegalArgumentException("Moderation response is blank");
		}
		try {
			JsonNode root = objectMapper.readTree(raw.trim());
			JsonNode results = root.path("results");
			if (results.isArray() && !results.isEmpty()) {
				JsonNode scoresNode = results.get(0).path("category_scores");
				if (!scoresNode.isObject()) {
					throw new IllegalArgumentException("Missing category_scores in moderation response");
				}
				double harassment = maxScore(scoresNode, "harassment", "harassment/threatening");
				double hate = maxScore(scoresNode, "hate", "hate/threatening");
				double sexual = maxScore(scoresNode, "sexual", "sexual/minors");
				double violence = maxScore(scoresNode, "violence", "violence/graphic");
				return new FourScores(harassment, hate, sexual, violence);
			}

			double harassment = requireFiniteScore(root, "harassment");
			double hate = requireFiniteScore(root, "hate");
			double sexual = requireFiniteScore(root, "sexual");
			double violence = requireFiniteScore(root, "violence");
			return new FourScores(harassment, hate, sexual, violence);
		} catch (IllegalArgumentException ex) {
			throw ex;
		} catch (Exception ex) {
			throw new IllegalArgumentException("Malformed moderation JSON", ex);
		}
	}

	public ModerationResult classify(FourScores scores, @Nullable String raw, UUID callId) {
		Objects.requireNonNull(scores, "scores must not be null");
		Objects.requireNonNull(callId, "callId must not be null");

		AiViolationCategory category = AiViolationCategory.HARASSMENT;
		double maxScore = scores.harassment();

		if (scores.hate() > maxScore) {
			maxScore = scores.hate();
			category = AiViolationCategory.HATE;
		}
		if (scores.sexual() > maxScore) {
			maxScore = scores.sexual();
			category = AiViolationCategory.SEXUAL;
		}
		if (scores.violence() > maxScore) {
			maxScore = scores.violence();
			category = AiViolationCategory.VIOLENCE;
		}

		ScoreBand band;
		if (maxScore >= HIGH_THRESHOLD) {
			band = ScoreBand.HIGH;
		} else if (maxScore >= SUSPICIOUS_THRESHOLD) {
			band = ScoreBand.SUSPICIOUS;
		} else {
			band = ScoreBand.CLEAN;
		}

		return ModerationResult.scored(maxScore, category, band, raw, callId);
	}

	private static double maxScore(JsonNode scoresNode, String primaryKey, String secondaryKey) {
		double primary = requireFiniteScore(scoresNode, primaryKey);
		JsonNode secondary = scoresNode.get(secondaryKey);
		if (secondary != null && !secondary.isMissingNode() && !secondary.isNull()) {
			return Math.max(primary, requireFiniteNumber(secondary, secondaryKey));
		}
		return primary;
	}

	private static double requireFiniteScore(JsonNode node, String field) {
		JsonNode child = node.get(field);
		if (child == null || child.isMissingNode() || child.isNull()) {
			throw new IllegalArgumentException("Missing moderation score: " + field);
		}
		return requireFiniteNumber(child, field);
	}

	private static double requireFiniteNumber(JsonNode node, String field) {
		if (!node.isNumber()) {
			throw new IllegalArgumentException("Non-numeric moderation score: " + field);
		}
		double value = node.asDouble();
		if (!Double.isFinite(value) || value < 0.0 || value > 1.0) {
			throw new IllegalArgumentException("Out-of-range moderation score for " + field);
		}
		return value;
	}
}
