package vn.ishare.post.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.ishare.post.entity.UpvoteChange;

public interface UpvoteChangeRepository extends JpaRepository<UpvoteChange, Long> {
}
