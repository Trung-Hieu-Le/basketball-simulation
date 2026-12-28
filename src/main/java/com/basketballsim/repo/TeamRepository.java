package com.basketballsim.repo;

import com.basketballsim.domain.Team;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Teams are soft-deleted (deleted_at). Methods named ...Active... skip deleted teams; the plain findAll/findById see
 * everything, which history pages need (a deleted team still shows in old seasons).
 */
public interface TeamRepository extends JpaRepository<Team, Long> {

    List<Team> findAllByOrderByNameAsc();

    List<Team> findAllByDeletedAtIsNullOrderByNameAsc();

    List<Team> findAllByDeletedAtIsNotNullOrderByNameAsc();

    long countByDeletedAtIsNull();

    long countByRegionId(Long regionId);

    /** Case-insensitive name check over active AND deleted teams (the name is unique in the table). */
    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    @Query("select t from Team t where lower(t.name) = lower(:name)")
    Optional<Team> findByNameIgnoreCase(@Param("name") String name);

    List<Team> findAllByIdInAndDeletedAtIsNull(java.util.Collection<Long> ids);
}
