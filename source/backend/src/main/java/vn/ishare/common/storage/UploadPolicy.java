package vn.ishare.common.storage;

import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.MediaType;

/** Module-owned limits on declared MIME types; not content inspection or antivirus scanning. */
public record UploadPolicy(long maxBytes, Set<String> contentTypes) {
	public UploadPolicy {
		Objects.requireNonNull(contentTypes);
		if (maxBytes <= 0 || contentTypes.isEmpty()) throw new IllegalArgumentException("Upload limits must be positive and types nonempty");
		contentTypes = contentTypes.stream().map(value -> {
			MediaType type = MediaType.parseMediaType(value);
			if (type.isWildcardType() || type.isWildcardSubtype()) throw new IllegalArgumentException("Upload MIME types must be explicit");
			return (type.getType() + "/" + type.getSubtype()).toLowerCase(Locale.ROOT);
		}).collect(Collectors.toUnmodifiableSet());
	}
}
