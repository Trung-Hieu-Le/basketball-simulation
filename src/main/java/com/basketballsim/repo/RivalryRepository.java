package com.basketballsim.repo;

import com.basketballsim.domain.Rivalry;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RivalryRepository extends JpaRepository<Rivalry, Long> {

    @Query("select distinct r from Rivalry r left join fetch r.teams order by r.name")
    List<Rivalry> findAllWithTeams();

    @Query("select r from Rivalry r left join fetch r.teams where r.id = :id")
    Optional<Rivalry> findWithTeams(@Param("id") Long id);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    /** Highest intensity of any rivalry that contains both teams; 0 = they are not rivals. */
    @Query("select coalesce(max(r.intensity), 0) from Rivalry r join r.teams a join r.teams b "
            + "where a.id = :x and b.id = :y and a.id <> b.id")
    int intensityBetween(@Param("x") Long teamX, @Param("y") Long teamY);
}
