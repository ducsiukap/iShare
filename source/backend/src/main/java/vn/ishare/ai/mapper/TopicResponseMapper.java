package vn.ishare.ai.mapper;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Parses raw topic names from AI JSON output without filtering against the Topic catalog.
 * Authoritative catalog validation and selection remain owned by the Topic module.
 */
@Component
public class TopicResponseMapper {

	private final ObjectMapper objectMapper;

	@Autowired
	public TopicResponseMapper() {
		this(new ObjectMapper());
	}

	public TopicResponseMapper(ObjectMapper objectMapper) {
		this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
	}

	public List<String> parseNames(String raw) {
		if (raw == null || raw.isBlank()) {
			throw new IllegalArgumentException("Topic suggestion response is blank");
		}
		try {
			JsonNode root = objectMapper.readTree(raw.trim());
			JsonNode arrayNode;
			if (root.isArray()) {
				arrayNode = root;
			} else if (root.isObject() && root.has("topics") && root.get("topics").isArray()) {
				arrayNode = root.get("topics");
			} else {
				throw new IllegalArgumentException("Topic suggestion JSON must contain a 'topics' array");
			}

			List<String> names = new ArrayList<>();
			for (JsonNode item : arrayNode) {
				if (!item.isTextual()) {
					throw new IllegalArgumentException("Topic suggestion item must be a string");
				}
				String trimmed = item.asText().trim();
				if (!trimmed.isBlank()) {
					names.add(trimmed);
				}
			}
			return List.copyOf(names);
		} catch (IllegalArgumentException ex) {
			throw ex;
		} catch (Exception ex) {
			throw new IllegalArgumentException("Malformed topic suggestion JSON", ex);
		}
	}
}
