package vn.ishare.notification.dto.response;

import vn.ishare.notification.spi.NotificationPostPort;

public record NotificationTarget(NotificationPostPort.TargetMode mode, String url) {}
