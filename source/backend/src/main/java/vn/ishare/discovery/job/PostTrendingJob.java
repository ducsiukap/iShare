package vn.ishare.discovery.job;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;
import vn.ishare.discovery.service.impl.TrendingRecomputeService;
@Component
public class PostTrendingJob {
 private final TrendingRecomputeService service;
 public PostTrendingJob(TrendingRecomputeService service){this.service=service;}
 public synchronized void recomputeNow(){service.recomputePosts();}
 @Scheduled(fixedDelayString="${app.trending.post-delay-ms:900000}",initialDelayString="${app.trending.post-delay-ms:900000}")
 public void scheduled(){recomputeNow();}
}
