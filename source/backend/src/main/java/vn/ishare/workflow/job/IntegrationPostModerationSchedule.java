package vn.ishare.workflow.job;

import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.config.FixedDelayTask;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

@Configuration(proxyBeanMethods = false)
@Profile("!test & integration-test & post-moderation & !docker-jobs")
class IntegrationPostModerationSchedule {

	@Bean
	ScheduledTaskRegistrar integrationPostModerationTasks(PostScanJob postScan, ContentRescanJob rescan) {
		Duration interval = Duration.ofSeconds(5);
		ScheduledTaskRegistrar tasks = new ScheduledTaskRegistrar();
		tasks.addFixedDelayTask(new FixedDelayTask(postScan::runOnce, interval, interval));
		tasks.addFixedDelayTask(new FixedDelayTask(rescan::runOnce, interval, interval));
		return tasks;
	}
}
