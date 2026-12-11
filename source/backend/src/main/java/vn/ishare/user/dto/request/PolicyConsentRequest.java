package vn.ishare.user.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.databind.JsonNode;

public record PolicyConsentRequest(
        @NotNull(message = "Vui lòng chọn phiên bản chính sách") @Positive(message = "Phiên bản chính sách phải là số nguyên dương") Long policyVersionId) {
    /**
     * Consent ids must never be truncated from a floating point number or coerced
     * from text.
     */
    @JsonCreator
    public static PolicyConsentRequest fromJson(@JsonProperty("policyVersionId") JsonNode value) {
        if (value == null || value.isNull())
            return new PolicyConsentRequest(null);
        if (!value.isIntegralNumber() || !value.canConvertToLong())
            throw new IllegalArgumentException("Phiên bản chính sách không hợp lệ");
        return new PolicyConsentRequest(value.longValue());
    }
}
