package vn.ishare.workflow.adapter;
import java.util.*;import org.springframework.stereotype.Component;import org.springframework.transaction.annotation.*;
import vn.ishare.discovery.spi.DiscoveryAiPort;import vn.ishare.ai.service.interfaces.AiService;
import vn.ishare.ai.dto.CallContext;import vn.ishare.ai.enums.ProviderOperation;import vn.ishare.common.enums.ConfigSwitchName;
@Component
public class DiscoveryAiAdapter implements DiscoveryAiPort {
 private final AiService ai;
 public DiscoveryAiAdapter(AiService ai){this.ai=ai;}
 public boolean isSearchAiAvailable(){return ai.isAvailable(ConfigSwitchName.AI_SEARCH);}
 /** Never allow provider latency to hold a database transaction/connection. */
 @Transactional(propagation=Propagation.NEVER)
 public Optional<float[]> embedQuery(String q){
  if(q==null||q.isBlank()||!isSearchAiAvailable())return Optional.empty();
  return ai.embedQuery(q,CallContext.inline(ProviderOperation.QUERY_EMBEDDING,null)).asOptional().map(float[]::clone);
 }
}
