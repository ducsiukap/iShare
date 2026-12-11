package vn.ishare.interaction.repository;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import vn.ishare.interaction.entity.Follow;
public interface ProfileFollowRepository extends JpaRepository<Follow,Long> {
 @Query("select distinct f.follower.id from Follow f where f.followedUser.id=:id and f.follower.id>:after order by f.follower.id")
 List<Long> followerIds(@Param("id") long targetId,@Param("after") long after,Pageable page);
 @Query("select distinct f.followedUser.id from Follow f where f.follower.id=:id and f.followedUser is not null and f.followedUser.id>:after order by f.followedUser.id")
 List<Long> followingIds(@Param("id") long targetId,@Param("after") long after,Pageable page);
}
