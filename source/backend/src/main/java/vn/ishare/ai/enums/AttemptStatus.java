package vn.ishare.ai.enums;

/** Outcome status of a single outbound provider attempt. */
public enum AttemptStatus {
	SUCCESS,
	AI_OFF,
	PROVIDER_ERROR,
	TIMEOUT,
	INVALID_OUTPUT
}
