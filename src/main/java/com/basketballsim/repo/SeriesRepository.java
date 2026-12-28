package com.basketballsim.repo;

import com.basketballsim.domain.Series;
import com.basketballsim.domain.SeriesPhase;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeriesRepository extends JpaRepository<Series, Long> {

    List<Series> findBySeasonId(Long seasonId);

    /**
     * The decided final of a phase in every season: the series without a conference (Finals for PLAYOFFS, the
     * Final for CUP). Play-In series always have a conference, so they never match.
     */
    @Query("select s from Series s join fetch s.season se join fetch s.winner "
            + "left join fetch s.teamA left join fetch s.teamB "
            + "where s.phase = :phase and s.conference is null and s.winner is not null "
            + "order by se.seasonNumber")
    List<Series> findDecidedFinals(@Param("phase") SeriesPhase phase);
}
