package vn.ishare.ai.dto;

/** Canonical four-category moderation scores, each finite within [0.0, 1.0]. */
public record FourScores(double harassment, double hate, double sexual, double violence) {

	public FourScores {
		validateScore(harassment, "harassment");
		validateScore(hate, "hate");
		validateScore(sexual, "sexual");
		validateScore(violence, "violence");
	}

	private static void validateScore(double value, String name) {
		if (!Double.isFinite(value) || value < 0.0 || value > 1.0) {
			throw new IllegalArgumentException(name + " score must be finite and in [0.0, 1.0]");
		}
	}
}
