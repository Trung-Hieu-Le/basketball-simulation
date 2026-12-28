package com.basketballsim.repo;

import com.basketballsim.domain.Game;
import com.basketballsim.domain.GameStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GameRepository extends JpaRepository<Game, Long> {

    long countBySeasonId(Long seasonId);

    long countBySeasonIdAndStatus(Long seasonId, GameStatus status);

    @Query("select g from Game g join fetch g.homeTeam join fetch g.awayTeam "
            + "where g.season.id = :seasonId and g.roundNo = :round order by g.id")
    List<Game> findRound(@Param("seasonId") Long seasonId, @Param("round") int round);

    /** Games not played yet, in play order, with everything the simulation needs. */
    @Query("select g from Game g join fetch g.homeTeam join fetch g.awayTeam join fetch g.referee "
            + "where g.season.id = :seasonId and g.status = com.basketballsim.domain.GameStatus.SCHEDULED "
            + "order by g.roundNo, g.id")
    List<Game> findOpen(@Param("seasonId") Long seasonId);

    /** Unplayed games of one round (what "simulate next round" needs, instead of the whole season). */
    @Query("select g from Game g join fetch g.homeTeam join fetch g.awayTeam join fetch g.referee "
            + "where g.season.id = :seasonId and g.roundNo = :round "
            + "and g.status = com.basketballsim.domain.GameStatus.SCHEDULED order by g.id")
    List<Game> findOpenInRound(@Param("seasonId") Long seasonId, @Param("round") int round);

    @Query("select g from Game g join fetch g.homeTeam join fetch g.awayTeam "
            + "where g.season.id = :seasonId and g.status = com.basketballsim.domain.GameStatus.PLAYED")
    List<Game> findPlayed(@Param("seasonId") Long seasonId);

    /** Scores of every played regular-season game, all seasons (for the statistics pages). */
    @Query("select new com.basketballsim.repo.ScoreLine(g.season.id, g.homeTeam.id, g.awayTeam.id, "
            + "g.homeScore, g.awayScore) from Game g where g.status = com.basketballsim.domain.GameStatus.PLAYED")
    List<ScoreLine> findAllPlayedScores();

    @Query("select g from Game g join fetch g.season join fetch g.homeTeam join fetch g.awayTeam "
            + "join fetch g.referee where g.id = :id")
    Optional<Game> findDetail(@Param("id") Long id);

    @Query("select coalesce(min(g.roundNo), 0) from Game g where g.season.id = :seasonId "
            + "and g.status = com.basketballsim.domain.GameStatus.SCHEDULED")
    int firstOpenRound(@Param("seasonId") Long seasonId);

    @Query("select coalesce(max(g.roundNo), 0) from Game g where g.season.id = :seasonId")
    int lastRound(@Param("seasonId") Long seasonId);
}
