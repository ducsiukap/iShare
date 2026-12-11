package vn.ishare.common.service.interfaces;

import org.springframework.web.multipart.MultipartFile;
import vn.ishare.common.storage.StoredFile;
import vn.ishare.common.storage.UploadPolicy;

/** File transport; authorization, attachment ownership and orphan cleanup belong to callers. */
public interface FileStorage {
	StoredFile store(MultipartFile file, UploadPolicy policy, String folder);
	void delete(StoredFile file);
 default String newImageKey(String folder){throw new UnsupportedOperationException("Reserved image keys unavailable");}
 default StoredFile storeImageAt(MultipartFile file,UploadPolicy policy,String publicId){throw new UnsupportedOperationException("Reserved image upload unavailable");}

}
