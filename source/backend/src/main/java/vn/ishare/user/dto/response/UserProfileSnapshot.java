package vn.ishare.user.dto.response;
import java.time.Instant;
import vn.ishare.user.enums.*;
public record UserProfileSnapshot(long userId,String username,String displayName,String avatarUrl,String bio,GradeLevel gradeLevel,Instant joinedAt,int points,AccountStatus status) {}
