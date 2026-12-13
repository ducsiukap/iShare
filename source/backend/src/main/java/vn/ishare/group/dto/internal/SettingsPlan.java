package vn.ishare.group.dto.internal;

import java.util.List;

public record SettingsPlan(long groupId, List<Long> requestIds, List<Long> requesterIds) {}
