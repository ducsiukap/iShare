package vn.ishare.discovery.job;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;
import vn.ishare.discovery.service.impl.TrendingRecomputeService;
@Component
public class TopicTagTrendingJob {
 private final TrendingRecomputeService service;
 public TopicTagTrendingJob(TrendingRecomputeService service){this.service=service;}
 public synchronized void recomputeNow(){service.recomputeTaxonomy();}
 @Scheduled(fixedDelayString="${app.trending.taxonomy-delay-ms:900000}",initialDelayString="${app.trending.taxonomy-delay-ms:900000}")
 public void scheduled(){recomputeNow();}
}
