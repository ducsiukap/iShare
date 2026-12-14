package vn.ishare.discovery.service.impl;
import java.util.*;import java.util.concurrent.*;import java.time.*;
import org.jspecify.annotations.Nullable;import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.*;import jakarta.annotation.PreDestroy;
import vn.ishare.common.security.CurrentUser;import vn.ishare.common.exception.*;import vn.ishare.discovery.dto.request.SearchPostsRequest;import vn.ishare.discovery.dto.response.SearchPageView;import vn.ishare.discovery.enums.*;import vn.ishare.discovery.spi.DiscoveryAiPort;import vn.ishare.discovery.service.interfaces.SearchService;
/** Provider call never retains a JDBC transaction; continuation neither calls AI nor spends quota. */
@Service
public class SearchServiceImpl implements SearchService {
 private final SearchRateLimiter limiter;private final DiscoveryAiPort ai;private final SearchReadTx reads;
 private final ExecutorService executor=Executors.newVirtualThreadPerTaskExecutor();private final Semaphore inFlight=new Semaphore(8);
 public SearchServiceImpl(SearchRateLimiter limiter,DiscoveryAiPort ai,SearchReadTx reads){this.limiter=limiter;this.ai=ai;this.reads=reads;}
 @Transactional(propagation=Propagation.NEVER)
 public SearchPageView search(@Nullable CurrentUser actor,String ip,SearchPostsRequest input){
  var r=validate(input);if(actor==null&&r.following())throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
  if(r.cursor()!=null)return reads.nextPage(actor,r);
  var permit=limiter.acquire(actor==null?null:actor.userId(),ip,SearchRateLimiter.RateBucket.SUBMIT);if(!permit.allowed())throw new BusinessException(CommonErrorCode.RATE_LIMITED).with("retryAfterSeconds",permit.retryAfterSeconds());
  float[] vector=null;
  if(actor!=null&&!r.q().isEmpty()&&inFlight.tryAcquire()){
   Future<Optional<float[]>> call=null;
   try{if(ai.isSearchAiAvailable()){call=executor.submit(()->ai.embedQuery(r.q()));vector=call.get(5,TimeUnit.SECONDS).orElse(null);}}
   catch(InterruptedException ex){Thread.currentThread().interrupt();}catch(Exception ignored){/* Per-request full-text fallback; never change global AI switches. */}
   finally{if(call!=null&&!call.isDone())call.cancel(true);inFlight.release();}
  }
  if(vector!=null){double norm=0;boolean valid=vector.length==1536;for(float value:vector){valid &= Float.isFinite(value);norm+=(double)value*value;}if(!valid||norm==0)vector=null;}
  return reads.firstPage(actor,r,vector);
 }
 static SearchPostsRequest validate(SearchPostsRequest input){
  String q=input.q()==null?"":input.q().strip();String tag=input.tag()==null?null:input.tag().strip();if(tag!=null&&tag.startsWith("#"))tag=tag.substring(1);if(tag!=null&&tag.isBlank())tag=null;
  if(q.length()>300||input.topicId()!=null&&input.topicId()<1||tag!=null&&tag.length()>30)throw new BusinessException(CommonErrorCode.BAD_REQUEST,"Bộ lọc tìm kiếm không hợp lệ");
  var time=input.time()==null?SearchTimeRange.ALL:input.time();var sort=input.sort()==null?SearchSort.RELEVANCE:input.sort();
  if(q.isEmpty()&&input.topicId()==null&&tag==null&&time==SearchTimeRange.ALL&&!input.following())throw new BusinessException(CommonErrorCode.BAD_REQUEST,"Nhập từ khóa hoặc chọn bộ lọc");
  if(q.isEmpty()&&sort==SearchSort.RELEVANCE)sort=SearchSort.NEWEST;
  return new SearchPostsRequest(q,input.topicId(),tag,time,input.following(),sort,input.cursor()==null||input.cursor().isBlank()?null:input.cursor());
 }
 @PreDestroy public void close(){executor.shutdownNow();}
}
