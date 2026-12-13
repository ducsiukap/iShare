package vn.ishare.post.service.impl;
import vn.ishare.post.dto.response.ProfilePostPage;

import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.*;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.service.interfaces.*;

@Service
public class ProfilePostReader {
    private final NamedParameterJdbcTemplate sql;
    private final ViewerAccessService viewers;
    private final UserPresentationService identities;
    public ProfilePostReader(NamedParameterJdbcTemplate sql, ViewerAccessService viewers, UserPresentationService identities) {
        this.sql=sql; this.viewers=viewers; this.identities=identities;
    }
    @Transactional(readOnly=true)
    public ProfilePostPage list(long id, String tab, String cursor, CurrentUser actor) {
        if (id<=0 || !(tab.equals("posts") || tab.equals("deleted"))) throw new BusinessException(CommonErrorCode.BAD_REQUEST);
        var viewer=viewers.resolveViewer(Optional.ofNullable(actor));
        var identity=identities.present(Set.of(id), viewer, UserPresentationService.Surface.PROFILE).get(id);
        if (!identity.contentVisible()) throw new BusinessException(CommonErrorCode.NOT_FOUND);
        boolean own=viewer.authenticated() && viewer.userId()==id;
        if (tab.equals("deleted") && !own) throw new BusinessException(CommonErrorCode.ACCESS_DENIED);
        var args=new MapSqlParameterSource("author",id).addValue("viewer",viewer.userId()==null ? -1L : viewer.userId());
        String restriction=own ? (tab.equals("deleted") ? "p.publish_state='DELETED'" : "p.publish_state<>'DELETED'") : """
            p.publish_state='PUBLISHED' AND p.mod_state='NORMAL' AND NOT p.is_anonymous
            AND (p.group_id IS NULL OR EXISTS (SELECT 1 FROM groups g WHERE g.id=p.group_id
                AND NOT g.is_deleted AND g.mod_state='NORMAL'
                AND (g.privacy='PUBLIC' OR EXISTS (SELECT 1 FROM group_members gm WHERE gm.group_id=g.id AND gm.user_id=:viewer))))
            """;
        String after="";
        if (cursor!=null) {
            try {
                String[] parts=new String(Base64.getUrlDecoder().decode(cursor),java.nio.charset.StandardCharsets.UTF_8).split("\\|",-1);
                if(parts.length!=2) throw new IllegalArgumentException();
                args.addValue("at",java.sql.Timestamp.from(Instant.parse(parts[0]))).addValue("last",Long.parseLong(parts[1]));
                after=" AND (p.created_at<:at OR (p.created_at=:at AND p.id<:last))";
            } catch (RuntimeException invalid) { throw new BusinessException(CommonErrorCode.BAD_REQUEST); }
        }
        var rows=sql.query("SELECT p.id,p.title,p.publish_state,p.created_at FROM posts p WHERE p.author_id=:author AND NOT p.is_permanently_deleted AND ("+restriction+")"+after+" ORDER BY p.created_at DESC,p.id DESC LIMIT 21",args,
            (rs,n)->new ProfilePostPage.Item(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getTimestamp(4).toInstant()));
        boolean more=rows.size()>20;
        var items=List.copyOf(rows.subList(0,Math.min(20,rows.size())));
        String next=null;
        if(more) { var last=items.getLast(); next=Base64.getUrlEncoder().withoutPadding().encodeToString((last.createdAt()+"|"+last.id()).getBytes(java.nio.charset.StandardCharsets.UTF_8)); }
        // Recheck target state before exposing the page.
        var current=identities.present(Set.of(id),viewer,UserPresentationService.Surface.PROFILE).get(id);
        if(!current.contentVisible() || current.accountStatus()!=identity.accountStatus()) throw new BusinessException(CommonErrorCode.NOT_FOUND);
        return new ProfilePostPage(items,next);
    }
}
