package vn.ishare.common.storage;

/** Preserve publicId and resourceType together for deletion; originalName is display metadata only. */
public record StoredFile(String url, String publicId, String resourceType, long bytes, String contentType, String originalName) {
}
