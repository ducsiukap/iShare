package vn.ishare.discovery.spi;
import java.util.Optional;
public interface DiscoveryAiPort {
 boolean isSearchAiAvailable();
 Optional<float[]> embedQuery(String normalizedQuery);
}
