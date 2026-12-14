package vn.ishare.discovery.service.impl;
import java.io.*;
import java.time.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import vn.ishare.common.config.properties.JwtProperties;
import vn.ishare.common.exception.*;
import vn.ishare.discovery.config.DiscoveryProperties;
/** Confidential, authenticated, domain-separated cursor; never an authorization grant. */
@Component
public class DiscoveryCursorCodec {
 public enum CursorKind { FEED, SEARCH, TRENDING }
 public record CursorPayload(CursorKind kind,@Nullable Long viewerId,String tab,String mode,Map<String,String> state,Instant issuedAt) {
  public CursorPayload { Objects.requireNonNull(kind);Objects.requireNonNull(tab);Objects.requireNonNull(mode);Objects.requireNonNull(issuedAt);state=Map.copyOf(state); }
 }
 private static final byte[] DOMAIN="ishare/discovery/cursor/v1".getBytes(StandardCharsets.UTF_8);
 private final SecretKeySpec key; private final Clock clock; private final Duration ttl;
 private final SecureRandom random=new SecureRandom();
 @Autowired public DiscoveryCursorCodec(JwtProperties jwt,Clock clock,DiscoveryProperties properties) {
  this(Base64.getDecoder().decode(jwt.secret()),clock,properties.cursorTtl());
 }
 public DiscoveryCursorCodec(byte[] secret,Clock clock,Duration ttl) {
  if(secret.length<32 || ttl.isNegative() || ttl.isZero())throw new IllegalArgumentException("Invalid cursor configuration");
  try {var digest=MessageDigest.getInstance("SHA-256");digest.update(DOMAIN);this.key=new SecretKeySpec(digest.digest(secret),"AES");}
  catch(GeneralSecurityException e){throw new IllegalStateException("Cursor encryption unavailable",e);}
  this.clock=clock;this.ttl=ttl;
 }
 public String encode(CursorPayload payload) {
  try {
   var buffer=new ByteArrayOutputStream();var out=new DataOutputStream(buffer);
   out.writeInt(1);out.writeUTF(payload.kind().name());out.writeLong(payload.viewerId()==null?0:payload.viewerId());
   out.writeUTF(payload.tab());out.writeUTF(payload.mode());out.writeLong(payload.issuedAt().getEpochSecond());out.writeInt(payload.issuedAt().getNano());
   if(payload.state().size()>32)throw new IllegalArgumentException("Cursor state too large");
   out.writeInt(payload.state().size());for(var entry:new TreeMap<>(payload.state()).entrySet()){out.writeUTF(entry.getKey());out.writeUTF(entry.getValue());}
   byte[] nonce=new byte[12];random.nextBytes(nonce);var cipher=Cipher.getInstance("AES/GCM/NoPadding");
   cipher.init(Cipher.ENCRYPT_MODE,key,new GCMParameterSpec(128,nonce));cipher.updateAAD(DOMAIN);
   byte[] encrypted=cipher.doFinal(buffer.toByteArray());var token=new ByteArrayOutputStream();token.write(nonce);token.write(encrypted);
   String result=Base64.getUrlEncoder().withoutPadding().encodeToString(token.toByteArray());
   if(result.length()>16384)throw new IllegalArgumentException("Cursor state too large");return result;
  }catch(IOException|GeneralSecurityException ex){throw new IllegalStateException("Cannot encode cursor",ex);}
 }
 public CursorPayload decode(String token,CursorKind kind,@Nullable Long viewerId) {
  try {
   if(token==null || token.isEmpty() || token.length()>16384 || !token.matches("[A-Za-z0-9_-]+"))throw invalid();
   byte[] raw=Base64.getUrlDecoder().decode(token);
   if(raw.length<29 || !Base64.getUrlEncoder().withoutPadding().encodeToString(raw).equals(token))throw invalid();
   var cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,Arrays.copyOf(raw,12)));cipher.updateAAD(DOMAIN);
   var in=new DataInputStream(new ByteArrayInputStream(cipher.doFinal(raw,12,raw.length-12)));
   if(in.readInt()!=1)throw invalid();var actualKind=CursorKind.valueOf(in.readUTF());long id=in.readLong();
   String tab=in.readUTF(),mode=in.readUTF();Instant issued=Instant.ofEpochSecond(in.readLong(),in.readInt());
   int size=in.readInt();if(size<0 || size>32 || id<0)throw invalid();Map<String,String> state=new HashMap<>();
   for(int i=0;i<size;i++)if(state.put(in.readUTF(),in.readUTF())!=null)throw invalid();
   Instant now=clock.instant();
   if(in.available()!=0 || actualKind!=kind || !Objects.equals(id==0?null:id,viewerId) || issued.isAfter(now) || (actualKind!=CursorKind.TRENDING && actualKind!=CursorKind.SEARCH && !now.isBefore(issued.plus(ttl))))throw invalid();
   if(actualKind==CursorKind.SEARCH && !now.isBefore(issued.plus(ttl)))throw new BusinessException(CommonErrorCode.CONFLICT,"Phiên tìm kiếm đã hết hạn, vui lòng tìm lại");
   return new CursorPayload(actualKind,id==0?null:id,tab,mode,state,issued);
  }catch(IOException|GeneralSecurityException|IllegalArgumentException|DateTimeException ex){throw invalid();}
 }
 public CursorPayload decode(String token,CursorKind kind,@Nullable Long viewerId,String tab,String mode) {
  var result=decode(token,kind,viewerId);if(!result.tab().equals(tab)||!result.mode().equals(mode))throw invalid();return result;
 }
 private static BusinessException invalid(){return new BusinessException(CommonErrorCode.BAD_REQUEST,"Con trỏ phân trang không hợp lệ hoặc hết hạn");}
}
