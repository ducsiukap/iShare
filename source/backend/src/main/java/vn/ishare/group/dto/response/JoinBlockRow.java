package vn.ishare.group.dto.response;

import vn.ishare.group.spi.GroupUserPort.PresentedUser;

public record JoinBlockRow(long blockId, PresentedUser user) {}
