package com.basketballsim.repo;

import com.basketballsim.domain.Season;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeasonRepository extends JpaRepository<Season, Long> {

    List<Season> findAllByOrderBySeasonNumberDesc();

    boolean existsByType(com.basketballsim.domain.SeasonType type);

    List<Season> findAllByTypeOrderBySeasonNumberDesc(com.basketballsim.domain.SeasonType type);

    @Query("select coalesce(max(s.seasonNumber), 0) from Season s")
    int maxSeasonNumber();

    /** Row lock for the rest of the transaction: serialises schedule generation and simulation per season. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Season s where s.id = :id")
    Optional<Season> lockById(@Param("id") Long id);
}
