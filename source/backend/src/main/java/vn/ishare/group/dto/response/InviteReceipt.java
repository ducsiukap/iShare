package vn.ishare.group.dto.response;

public record InviteReceipt(long groupId, long recipientId, boolean sent) {}
