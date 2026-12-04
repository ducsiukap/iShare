package vn.ishare.common.enums;

/** Closed inventory and bootstrap values from FR-M10 / BR-M10-26. */
public enum ConfigSwitchName {
	AI_ENABLED, AI_SEARCH, AI_MODERATION, AI_TOPIC_SUGGESTION,
	MAINTENANCE_MODE, REGISTRATION_PAUSED, GROUP_ENABLED, CHAT_ENABLED, GAMIFICATION_ENABLED;

	public SwitchStatus initialStatus() {
		return this == MAINTENANCE_MODE || this == REGISTRATION_PAUSED ? SwitchStatus.OFF : SwitchStatus.ON;
	}

	public boolean isAiFeature() {
		return this == AI_SEARCH || this == AI_MODERATION || this == AI_TOPIC_SUGGESTION;
	}
}
