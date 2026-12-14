package vn.ishare.discovery.service.impl;
import java.time.*;
import java.text.Collator;
import java.util.Locale;
import org.springframework.stereotype.Component;
@Component
public class TrendingScoreCalculator {
 public double postScore(Instant publishedAt,Instant now,long upvotes,long comments,long bookmarks){
  var age=Duration.between(publishedAt,now);
  if(age.isNegative()||age.compareTo(Duration.ofDays(28))>0)return 0;
  double days=age.getSeconds()/86400.0+age.getNano()/86400000000000.0;
  return Math.pow(0.5,days/7)*(1+2.0*upvotes+comments+bookmarks);
 }
 public int taxonomyScore(long posts,long upvotes,long comments,long bookmarks){
  return Math.toIntExact(Math.addExact(Math.addExact(posts,Math.multiplyExact(2,upvotes)),Math.addExact(comments,bookmarks)));
 }
 public int compareNames(String a,String b){return Collator.getInstance(Locale.forLanguageTag("vi-VN")).compare(a,b);}
}
