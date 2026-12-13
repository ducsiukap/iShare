package vn.ishare.common.enums;

/** The 12 persisted action names approved in CD-M08 / BR-M08-39. */
public enum ModerationActionType {
	WARN, REMOVE_AI_WARNING, BAN, UNBAN, HIDE_CONTENT,
	HIDE_GROUP, LOCK_GROUP, UNLOCK_GROUP, CONCLUDE_CASE,
	DISABLE_TAG, ENABLE_TAG, CHANGE_POST_TOPIC_TAG;

	/** Actions whose specification permits omitting a reason (FR-M05-09.07, FR-M05-10.06, FR-M05-11.07). */
	public boolean allowsBlankReason() {
		return this == DISABLE_TAG || this == ENABLE_TAG || this == CHANGE_POST_TOPIC_TAG;
	}
}
