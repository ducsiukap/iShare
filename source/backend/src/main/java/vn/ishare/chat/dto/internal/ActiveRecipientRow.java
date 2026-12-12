package vn.ishare.chat.dto.internal;

import vn.ishare.user.enums.AccountStatus;

/** An ACTIVE member of a conversation and the status of that member's account. */
public record ActiveRecipientRow(long userId, AccountStatus status) { }
