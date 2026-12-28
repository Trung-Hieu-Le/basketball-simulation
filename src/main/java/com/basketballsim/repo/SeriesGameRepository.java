package com.basketballsim.repo;

import com.basketballsim.domain.SeriesGame;
import com.basketballsim.domain.SeriesPhase;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeriesGameRepository extends JpaRepository<SeriesGame, Long> {

    List<SeriesGame> findBySeriesIdOrderByGameNoAsc(Long seriesId);

    /** Every game of every series of a season (single-game cards need their score). */
    List<SeriesGame> findBySeriesSeasonIdOrderBySeriesIdAscGameNoAsc(Long seasonId);

    /** Scores of every played game of the given phase, all seasons (for the statistics pages). */
    @Query("select new com.basketballsim.repo.ScoreLine(s.season.id, sg.homeTeam.id, sg.awayTeam.id, "
            + "sg.homeScore, sg.awayScore) from SeriesGame sg join sg.series s "
            + "where sg.status = com.basketballsim.domain.GameStatus.PLAYED and s.phase = :phase")
    List<ScoreLine> findPlayedScores(@Param("phase") SeriesPhase phase);
}
