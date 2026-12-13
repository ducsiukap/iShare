package vn.ishare.topic.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.topic.entity.Tag;

public interface TagRepository extends JpaRepository<Tag, Long> {

	@Query("""
		select t from Tag t
		where lower(function('unaccent', t.name)) like concat('%', lower(function('unaccent', cast(:normalizedQuery as string))), '%') escape '!'
		""")
	Page<Tag> searchForMod(@Param("normalizedQuery") String normalizedQuery, Pageable pageable);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select t from Tag t where t.id = :tagId")
	Optional<Tag> findByIdForUpdate(@Param("tagId") Long tagId);
}
