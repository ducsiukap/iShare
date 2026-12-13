package vn.ishare.ai.mapper;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/** Parses and validates 1536-dimensional finite float vectors; never pads or truncates. */
@Component
public class EmbeddingMapper {

	public static final int EXPECTED_DIMENSION = 1536;

	private final ObjectMapper objectMapper;

	@Autowired
	public EmbeddingMapper() {
		this(new ObjectMapper());
	}

	public EmbeddingMapper(ObjectMapper objectMapper) {
		this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
	}

	public float[] parse(String raw) {
		if (raw == null || raw.isBlank()) {
			throw new IllegalArgumentException("Embedding response is blank");
		}
		try {
			JsonNode root = objectMapper.readTree(raw.trim());
			if (!root.isArray() || root.size() != EXPECTED_DIMENSION) {
				throw new IllegalArgumentException("Embedding vector must be an array of length " + EXPECTED_DIMENSION);
			}
			float[] vector = new float[EXPECTED_DIMENSION];
			for (int i = 0; i < EXPECTED_DIMENSION; i++) {
				JsonNode el = root.get(i);
				if (el == null || !el.isNumber()) {
					throw new IllegalArgumentException("Embedding element at index " + i + " is not numeric");
				}
				float value = (float) el.asDouble();
				if (!Float.isFinite(value)) {
					throw new IllegalArgumentException("Embedding element at index " + i + " is not finite");
				}
				vector[i] = value;
			}
			return vector;
		} catch (IllegalArgumentException ex) {
			throw ex;
		} catch (Exception ex) {
			throw new IllegalArgumentException("Malformed embedding JSON", ex);
		}
	}

	public boolean validate(float @Nullable [] vector) {
		if (vector == null || vector.length != EXPECTED_DIMENSION) {
			return false;
		}
		for (float v : vector) {
			if (!Float.isFinite(v)) {
				return false;
			}
		}
		return true;
	}
}
