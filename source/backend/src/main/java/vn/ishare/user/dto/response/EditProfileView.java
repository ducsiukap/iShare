package vn.ishare.user.dto.response;
import vn.ishare.user.enums.GradeLevel;
public record EditProfileView(String username,String displayName,String bio,GradeLevel gradeLevel,String avatarUrl) {}
