package vn.ishare.user.service.impl;
import java.util.*;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.ishare.common.security.*;
import vn.ishare.common.service.interfaces.FileStorage;
import vn.ishare.common.storage.UploadPolicy;
import vn.ishare.common.exception.*;
import vn.ishare.user.dto.response.AvatarChangeView;
import vn.ishare.user.repository.AvatarAssetRepository;
import vn.ishare.user.service.interfaces.AvatarService;
import vn.ishare.user.validation.ImageValidator;
@Service @Transactional(propagation=Propagation.NEVER)
public class AvatarServiceImpl implements AvatarService {
 private final AvatarWriteTx writes;private final FileStorage storage;private final ImageValidator validator;private final AccountGate gate;private final AvatarAssetRepository assets;
 private final ReentrantReadWriteLock operations=new ReentrantReadWriteLock();
 public AvatarServiceImpl(AvatarWriteTx writes,FileStorage storage,ImageValidator validator,AccountGate gate,AvatarAssetRepository assets){this.writes=writes;this.storage=storage;this.validator=validator;this.gate=gate;this.assets=assets;}
 public AvatarChangeView change(CurrentUser actor,MultipartFile file){
  operations.readLock().lock();
  try{
   // Check authority before decoding or contacting the provider; the writer rechecks under locks.
   var decision=gate.check(actor,RequestOperation.CHANGE_AVATAR);if(!decision.allowed()) throw denied(decision);
   byte[] original=validator.validateOriginal(file);file=new vn.ishare.user.validation.ValidatedAvatar(file,original);String key=storage.newImageKey("avatars/u"+actor.userId());long id=writes.reserve(actor,key);
   vn.ishare.common.storage.StoredFile fresh;
   try{fresh=storage.storeImageAt(file,new UploadPolicy(ImageValidator.MAX_BYTES,UploadPolicy.IMAGE_TYPES),key);}catch(RuntimeException unknown){throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE);}
   AvatarWriteTx.Replacement result;
   try{result=writes.replace(actor,id,fresh);}catch(RuntimeException unknown){
    // A fresh locked reference check is safe even if commit acknowledgement was lost.
    try{cleanup(id);}catch(RuntimeException unavailable){/* Journal retains repair work; never blindly delete fresh. */}
    throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE);
   }
   String cleanup=result.oldAssetId()==null?"NOT_NEEDED":cleanup(result.oldAssetId());
   if(result.legacyPending()) cleanup="PENDING";
   return new AvatarChangeView(result.url(),cleanup);
  }finally{operations.readLock().unlock();}
 }
 private String cleanup(long id){try{var claim=writes.claim(id);if(claim==null)return "NOT_NEEDED";storage.delete(claim.file());writes.ack(claim);return "DONE";}catch(RuntimeException failure){return "PENDING";}}
 private void admin(CurrentUser actor){var decision=gate.check(actor,RequestOperation.ADMIN);if(!decision.allowed()) throw denied(decision);}
 public String reconcile(CurrentUser operator,long id){admin(operator);operations.writeLock().lock();try{return cleanup(id);}finally{operations.writeLock().unlock();}}
 public List<vn.ishare.user.dto.response.AvatarAssetInventory> inventory(CurrentUser operator,long after){admin(operator);return assets.inventory(Math.max(0,after),org.springframework.data.domain.PageRequest.of(0,50)).stream().map(writes::inventory).toList();}
 private static BusinessException denied(GateDecision decision){return new BusinessException(decision.status()==401?CommonErrorCode.UNAUTHENTICATED:decision.status()==503?CommonErrorCode.SERVICE_UNAVAILABLE:CommonErrorCode.ACCESS_DENIED);}
}
