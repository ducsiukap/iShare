package vn.ishare.common.bootstrap;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import vn.ishare.common.service.interfaces.FeatureSwitchService;

/** Fails startup on invalid reference data rather than inventing runtime switch defaults. */
@Component
@Order(0)
public class ConfigSwitchInitializer implements ApplicationRunner {
	private final FeatureSwitchService service;
	public ConfigSwitchInitializer(FeatureSwitchService service) { this.service = service; }

	@Override public void run(ApplicationArguments args) {
		service.initializeDefaults();
		service.snapshot();
	}
}
