package com.basketballsim.repo;

import com.basketballsim.domain.CupGame;
import com.basketballsim.domain.GameStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CupGameRepository extends JpaRepository<CupGame, Long> {

    long countBySeasonId(Long seasonId);

    long countBySeasonIdAndStatus(Long seasonId, GameStatus status);

    List<CupGame> findBySeasonIdAndRoundNoOrderByConferenceAscDivisionAscIdAsc(Long seasonId, int roundNo);

    List<CupGame> findBySeasonIdAndStatus(Long seasonId, GameStatus status);

    /** Scores of every played cup group game, all seasons (for the statistics pages). */
    @Query("select new com.basketballsim.repo.ScoreLine(g.season.id, g.homeTeam.id, g.awayTeam.id, "
            + "g.homeScore, g.awayScore) from CupGame g where g.status = com.basketballsim.domain.GameStatus.PLAYED")
    List<ScoreLine> findAllPlayedScores();

    @Query("select coalesce(min(g.roundNo), 0) from CupGame g where g.season.id = :seasonId "
            + "and g.status = com.basketballsim.domain.GameStatus.SCHEDULED")
    int firstOpenRound(@Param("seasonId") Long seasonId);

    @Query("select coalesce(max(g.roundNo), 0) from CupGame g where g.season.id = :seasonId")
    int lastRound(@Param("seasonId") Long seasonId);
}
