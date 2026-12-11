package vn.ishare.user.entity;
import jakarta.persistence.*;
import java.time.Instant;
import lombok.*;
@Entity @Table(name="user_avatar_assets",indexes={@Index(name="ix_avatar_assets_user",columnList="user_id"),@Index(name="ix_avatar_assets_cleanup_plan",columnList="cleanup_plan_id")}) @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class AvatarAsset {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false) private long userId;
 @Column(nullable=false,unique=true,length=255) private String publicId;
 @Column(nullable=false,length=30) private String state;
 @Column(columnDefinition="text") private String url;
 private long bytes;
 @Column(length=40) private String contentType;
 @Column(length=36) private String claimToken;
 @Column(nullable=false,columnDefinition="timestamptz") private Instant createdAt;
 public AvatarAsset(long userId,String publicId,Instant now){this.userId=userId;this.publicId=publicId;this.createdAt=now;state="RESERVED";}
 public void attach(vn.ishare.common.storage.StoredFile file){url=file.url();bytes=file.bytes();contentType=file.contentType();state="CURRENT";}
 public void pending(){state="DELETE_PENDING";}
 public void claim(){state="DELETING";if(claimToken==null)claimToken=java.util.UUID.randomUUID().toString();}
 public void deleted(){state="DELETED";}
 public vn.ishare.common.storage.StoredFile stored(){return new vn.ishare.common.storage.StoredFile(url==null?"":url,publicId,"image",bytes,contentType==null?"image/png":contentType,"avatar");}
 @Column(name="cleanup_plan_id") private Long cleanupPlanId;
 public void stageErasure(long planId){cleanupPlanId=planId;url=null;bytes=0;contentType=null;if(!state.equals("RESERVED") && !state.equals("DELETED"))pending();}

}
