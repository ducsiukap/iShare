package vn.ishare.common.integration.storage;

import com.cloudinary.Cloudinary;
import java.io.IOException;
import java.net.URI;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.service.interfaces.FileStorage;
import vn.ishare.common.storage.StoredFile;
import vn.ishare.common.storage.UploadPolicy;

/** Created by CloudinaryConfiguration; absent credentials never produce fabricated uploads. */
public class CloudinaryFileStorage implements FileStorage {
	private static final Set<String> RESOURCE_TYPES = Set.of("image", "video", "raw");
	private final @Nullable Cloudinary client;
	private final String rootFolder;

	public CloudinaryFileStorage(@Nullable Cloudinary client, String rootFolder) {
		this.client = client;
		this.rootFolder = folderPart(rootFolder);
	}

	@Override public StoredFile store(MultipartFile file, UploadPolicy policy, String folder) {
		Cloudinary active = requireClient();
		Objects.requireNonNull(file);
		Objects.requireNonNull(policy);
		String targetFolder = folderPart(folder);
		if (!rootFolder.isEmpty()) targetFolder = targetFolder.isEmpty() ? rootFolder : rootFolder + "/" + targetFolder;
		validateSize(file.getSize(), policy);
		String contentType = declaredType(file.getContentType());
		if (!policy.contentTypes().contains(contentType)) throw new BusinessException(CommonErrorCode.UNSUPPORTED_MEDIA_TYPE);
		byte[] bytes;
		try {
			bytes = file.getBytes();
		} catch (IOException error) {
			throw unavailable();
		}
		validateSize(bytes.length, policy);
		Map<?, ?> result;
		try {
			result = active.uploader().upload(bytes, Map.of("folder", targetFolder, "resource_type", "auto"));
		} catch (IOException | RuntimeException error) {
			throw unavailable();
		}
		return metadata(result, contentType, safeOriginalName(file.getOriginalFilename()));
	}

	@Override public void delete(StoredFile file) {
		Cloudinary active = requireClient();
		Objects.requireNonNull(file);
		if (file.publicId() == null || file.publicId().isBlank() || file.resourceType() == null
			|| !RESOURCE_TYPES.contains(file.resourceType())) throw new BusinessException(CommonErrorCode.BAD_REQUEST);
		try {
			Map<?, ?> result = active.uploader().destroy(file.publicId(), Map.of("resource_type", file.resourceType()));
			if (result == null || !("ok".equals(result.get("result")) || "not found".equals(result.get("result")))) {
				throw unavailable();
			}
		} catch (IOException | RuntimeException error) {
			throw unavailable();
		}
	}

	private Cloudinary requireClient() {
		if (client == null) throw unavailable();
		return client;
	}

	private static void validateSize(long size, UploadPolicy policy) {
		if (size <= 0) throw new BusinessException(CommonErrorCode.BAD_REQUEST);
		if (size > policy.maxBytes()) throw new BusinessException(CommonErrorCode.PAYLOAD_TOO_LARGE);
	}

	private static String declaredType(@Nullable String value) {
		if (value == null) throw new BusinessException(CommonErrorCode.UNSUPPORTED_MEDIA_TYPE);
		try {
			MediaType type = MediaType.parseMediaType(value);
			return (type.getType() + "/" + type.getSubtype()).toLowerCase(Locale.ROOT);
		} catch (IllegalArgumentException error) {
			throw new BusinessException(CommonErrorCode.UNSUPPORTED_MEDIA_TYPE);
		}
	}

	private static String folderPart(@Nullable String folder) {
		if (folder == null || folder.isBlank()) return "";
		if (!folder.matches("[A-Za-z0-9_-]+(/[A-Za-z0-9_-]+)*")) throw new BusinessException(CommonErrorCode.BAD_REQUEST);
		return folder;
	}

	private static String safeOriginalName(@Nullable String original) {
		if (original == null) return "file";
		String value = original.replace('\\', '/');
		value = value.substring(value.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "");
		return value.isBlank() || value.equals(".") || value.equals("..") ? "file" : value;
	}

	private static StoredFile metadata(@Nullable Map<?, ?> result, String type, String originalName) {
		if (result == null || !(result.get("secure_url") instanceof String url) || url.isBlank()
			|| !(result.get("public_id") instanceof String id) || id.isBlank()
			|| !(result.get("resource_type") instanceof String resource) || !RESOURCE_TYPES.contains(resource)
			|| !(result.get("bytes") instanceof Number bytes) || bytes.longValue() <= 0) throw unavailable();
		try {
			URI uri = URI.create(url);
			if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) throw unavailable();
		} catch (IllegalArgumentException error) {
			throw unavailable();
		}
		return new StoredFile(url, id, resource, bytes.longValue(), type, originalName);
	}

	private static BusinessException unavailable() {
		return new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE);
	}
 @Override public String newImageKey(String folder){String path=folderPart(folder);return (rootFolder.isEmpty()?"":rootFolder+"/")+(path.isEmpty()?"":path+"/")+java.util.UUID.randomUUID();}
 @Override public StoredFile storeImageAt(MultipartFile file,UploadPolicy policy,String publicId){
  var active=requireClient();
  if(publicId==null || !publicId.matches("[A-Za-z0-9_-]+(/[A-Za-z0-9_-]+)*") || (!rootFolder.isEmpty() && !publicId.startsWith(rootFolder+"/"))) throw new BusinessException(CommonErrorCode.BAD_REQUEST);
  validateSize(file.getSize(),policy);String type=declaredType(file.getContentType());if(!policy.contentTypes().contains(type)) throw new BusinessException(CommonErrorCode.UNSUPPORTED_MEDIA_TYPE);
  try{
   byte[] bytes=file.getBytes();validateSize(bytes.length,policy);
   var result=metadata(active.uploader().upload(bytes,Map.of("public_id",publicId,"resource_type","image","overwrite",false,"unique_filename",false,"use_filename",false)),type,safeOriginalName(file.getOriginalFilename()));
   if(!publicId.equals(result.publicId()) || !"image".equals(result.resourceType()) || result.bytes()!=bytes.length) throw unavailable();return result;
  }catch(IOException error){throw unavailable();}catch(RuntimeException error){throw unavailable();}
 }

}
