package vn.ishare.user.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Objects;
import lombok.*;
import org.hibernate.annotations.Immutable;

/** Consumed-proof ledger. Locators are snapshots, not live associations to deletable sessions. */
@Entity @Immutable
@Table(name="refresh_token_history",indexes={@Index(name="ix_refresh_history_user",columnList="user_snapshot_id"),
    @Index(name="ix_refresh_history_sid",columnList="source_sid")})
@Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class RefreshTokenHistory {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(name="token_hash",nullable=false,unique=true,length=64,updatable=false) private String tokenHash;
    @Column(name="user_snapshot_id",nullable=false,updatable=false) private long userSnapshotId;
    @Column(name="source_sid",nullable=false,updatable=false) private long sourceSid;
    @Column(name="used_at",nullable=false,updatable=false,columnDefinition="timestamptz") private Instant usedAt;
    public RefreshTokenHistory(String tokenHash,long userId,long sid,Instant usedAt) {
        if (tokenHash==null || !tokenHash.matches("[a-f0-9]{64}") || userId<=0 || sid<=0)
            throw new IllegalArgumentException("Invalid refresh proof history");
        this.tokenHash=tokenHash; this.userSnapshotId=userId; this.sourceSid=sid; this.usedAt=Objects.requireNonNull(usedAt);
    }
}
