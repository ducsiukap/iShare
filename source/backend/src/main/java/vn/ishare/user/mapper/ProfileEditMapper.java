package vn.ishare.user.mapper;
import org.springframework.stereotype.Component;
import vn.ishare.user.entity.*;
import vn.ishare.user.dto.response.EditProfileView;
@Component
public class ProfileEditMapper {
 public EditProfileView map(User user,Profile profile){return new EditProfileView(user.getUsername(),user.getDisplayName(),profile==null || profile.getBio()==null?"":profile.getBio(),profile==null?null:profile.getGradeLevel(),profile==null?null:profile.getAvatar());}
}
