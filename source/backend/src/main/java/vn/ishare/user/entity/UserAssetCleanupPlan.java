package vn.ishare.user.entity;
import jakarta.persistence.*;
import lombok.*;
@Entity @Table(name="user_asset_cleanup_plans") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class UserAssetCleanupPlan {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,unique=true) private long userId;
 @Column(length=64) private String legacyFingerprint;
 private boolean complete;
 public UserAssetCleanupPlan(long userId,String legacyFingerprint){this.userId=userId;this.legacyFingerprint=legacyFingerprint;}
 public void completed(){if(legacyFingerprint!=null)throw new IllegalStateException("Legacy assets need ownership review");complete=true;}
}
