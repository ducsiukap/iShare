package vn.ishare.group.service.impl;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.group.spi.GroupUserPort.ActorContext;

@Component
public class GroupFeaturePolicy {

	private static final String BUSY_MESSAGE = "Hệ thống đang bận, vui lòng thử lại sau";

	private final FeatureSwitchService featureSwitches;

	public GroupFeaturePolicy(FeatureSwitchService featureSwitches) {
		this.featureSwitches = featureSwitches;
	}

	public void requireEnabledOrAdmin(@Nullable ActorContext actor) {
		if (actor != null && actor.isAdmin()) {
			return;
		}
		if (!featureSwitches.isOn(ConfigSwitchName.GROUP_ENABLED)) {
			throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE, BUSY_MESSAGE);
		}
	}
}
