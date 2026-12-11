package vn.ishare.user.dto.request;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonCreator;
import tools.jackson.databind.JsonNode;
import vn.ishare.user.enums.GradeLevel;
import vn.ishare.common.exception.*;
import vn.ishare.common.exception.ApiExceptionHandler.ValidationError;
/** Immutable presence-aware input; absent, explicit null and text are distinct. */
@io.swagger.v3.oas.annotations.media.Schema(implementation=ProfilePatch.Documentation.class)
public final class ProfilePatch {
 @io.swagger.v3.oas.annotations.media.Schema(name="ProfilePatch",description="Only supplied fields are changed. username/displayName/bio must be strings when supplied; gradeLevel may be null to clear it. Unknown fields are rejected.",additionalProperties=io.swagger.v3.oas.annotations.media.Schema.AdditionalPropertiesValue.FALSE)
 public record Documentation(String username,String displayName,String bio,
  @io.swagger.v3.oas.annotations.media.Schema(nullable=true) GradeLevel gradeLevel) {}

 private final Map<String,JsonNode> fields;
 @JsonCreator(mode=JsonCreator.Mode.DELEGATING)
 public ProfilePatch(JsonNode input){
  if(input==null || !input.isObject()) throw new IllegalArgumentException("Dữ liệu yêu cầu không hợp lệ");
  var values=new HashMap<String,JsonNode>();
  for(var entry:input.properties()){
   if(!Set.of("username","displayName","bio","gradeLevel").contains(entry.getKey())) throw new IllegalArgumentException("Trường không được hỗ trợ");
   values.put(entry.getKey(),entry.getValue());
  }
  fields=Map.copyOf(values);
 }
 public boolean has(String name){return fields.containsKey(name);}
 public String text(String name){var node=fields.get(name);if(node==null || !node.isString()) throw invalid(name);return node.stringValue();}
 public GradeLevel grade(){var node=fields.get("gradeLevel");if(node==null || node.isNull()) return null;try{return GradeLevel.valueOf(text("gradeLevel"));}catch(IllegalArgumentException invalid){throw invalid("gradeLevel");}}
 private static BusinessException invalid(String field){return new BusinessException(CommonErrorCode.VALIDATION_FAILED).with("errors",List.of(new ValidationError(field,"Giá trị không hợp lệ.")));}
 @Override public String toString(){return "ProfilePatch[redacted]";}
}
