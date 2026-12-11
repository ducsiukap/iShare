package vn.ishare.user.service.interfaces;
import org.springframework.web.multipart.MultipartFile;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.response.AvatarChangeView;
public interface AvatarService {AvatarChangeView change(CurrentUser actor,MultipartFile file);String reconcile(CurrentUser operator,long assetId);java.util.List<vn.ishare.user.dto.response.AvatarAssetInventory> inventory(CurrentUser operator,long after);}
