package com.basketballsim.repo;

import com.basketballsim.domain.Series;
import com.basketballsim.domain.SeriesPhase;
import com.basketballsim.domain.SeriesStage;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeriesRepository extends JpaRepository<Series, Long> {

    List<Series> findBySeasonId(Long seasonId);

    /**
     * Decided series of one stage (FINAL or THIRD) of a phase, for every season that is COMPLETED. Play-In series
     * have the CONFERENCE stage, so they never match.
     */
    @Query("select s from Series s join fetch s.season se join fetch s.winner "
            + "left join fetch s.teamA left join fetch s.teamB "
            + "where s.phase = :phase and s.stage = :stage and s.winner is not null "
            + "and se.status = com.basketballsim.domain.SeasonStatus.COMPLETED order by se.seasonNumber")
    List<Series> findDecided(@Param("phase") SeriesPhase phase, @Param("stage") SeriesStage stage);
}
