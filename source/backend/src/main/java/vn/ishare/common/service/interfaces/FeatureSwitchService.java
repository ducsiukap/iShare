package vn.ishare.common.service.interfaces;

import java.util.Map;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.enums.SwitchStatus;

public interface FeatureSwitchService {
	boolean isOn(ConfigSwitchName name);
	boolean isAiOn(ConfigSwitchName feature);
	Map<ConfigSwitchName, Boolean> snapshot();
	Map<ConfigSwitchName, Boolean> publicConfig();
	void set(ConfigSwitchName name, SwitchStatus status);
	void requireOn(ConfigSwitchName name);
	/** Bootstrap operation: inserts missing reference rows, never overwrites stored values. */
	void initializeDefaults();
}
