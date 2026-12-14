package vn.ishare.discovery.config;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
@ConfigurationProperties("app.discovery")
public record DiscoveryProperties(@DefaultValue("10m") Duration cursorTtl) {
 public DiscoveryProperties { if(cursorTtl==null || cursorTtl.isNegative() || cursorTtl.isZero() || cursorTtl.compareTo(Duration.ofHours(1))>0) throw new IllegalArgumentException("Cursor TTL must be within one hour"); }
}
