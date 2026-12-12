package vn.ishare.chat.service.impl;

import java.util.Optional;
import org.springframework.stereotype.Service;
import vn.ishare.chat.service.interfaces.ChatAccessService;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.user.enums.UserRole;
import vn.ishare.user.service.interfaces.ViewerAccessService;

@Service
public class ChatAccessServiceImpl implements ChatAccessService {
	static final String BUSY_MESSAGE = "Hệ thống đang bận, vui lòng thử lại sau";

	private final FeatureSwitchService switches;
	private final ViewerAccessService viewers;

	public ChatAccessServiceImpl(FeatureSwitchService switches, ViewerAccessService viewers) {
		this.switches = switches;
		this.viewers = viewers;
	}

	@Override
	public void requireChatEnabled(CurrentUser actor) {
		if (switches.isOn(ConfigSwitchName.CHAT_ENABLED)) return;
		boolean admin = viewers.resolveViewer(Optional.of(actor)).role() == UserRole.ADMIN;
		// featureDisabled is the flag the app shell reads to tell this 403 from a permission error.
		if (!admin) throw new BusinessException(CommonErrorCode.FEATURE_DISABLED, BUSY_MESSAGE).with("featureDisabled", true);
	}
}
