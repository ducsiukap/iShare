package vn.ishare.discovery.service.impl;
import java.text.Normalizer;import java.util.*;import vn.ishare.discovery.enums.SearchSort;
/** Pure math and plain-text formatting; no database or provider side effects. */
public final class SearchRanking {
 private SearchRanking(){}
 public static String normalizeText(String s){return Normalizer.normalize(Objects.requireNonNullElse(s,""),Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT).replace('đ','d');}
 public static Set<String> words(String s){var result=new LinkedHashSet<String>();for(String word:normalizeText(s).split("[^\\p{L}\\p{N}]+"))if(!word.isBlank())result.add(word);return result;}
 public static double fullText(String q,String title,String body){var terms=words(q);if(terms.isEmpty())return 0;var text=words(title+" "+body);return terms.stream().filter(text::contains).count()/(double)terms.size();}
 public static double semantic(double cosine){return Math.max(0,Math.min(1,(cosine+1)/2));}
 public static double engagement(long upvotes,long comments){return 2*Math.log1p(Math.max(0,upvotes))+Math.log1p(Math.max(0,comments));}
 public static double normalize(double value,double min,double max){return max==min?0:(value-min)/(max-min);}
 public static double finalScore(double relevance,double normalized,boolean heavy,SearchSort sort){double score=0.8*relevance+0.2*normalized;return heavy&&sort==SearchSort.RELEVANCE?score*0.5:score;}
 public static String excerpt(String plain){String text=Objects.requireNonNullElse(plain,"").strip();if(text.codePointCount(0,text.length())<=150)return text;int end=text.offsetByCodePoints(0,149);int space=text.lastIndexOf(' ',end);return text.substring(0,space>0?space:end).stripTrailing()+"…";}
}
