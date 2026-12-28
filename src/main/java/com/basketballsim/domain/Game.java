package com.basketballsim.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * One regular-season game. Associations are LAZY: always load them with the join-fetch queries in GameRepository
 * (open-in-view is off, so a lazy proxy touched in a template would fail).
 */
@Entity
@Table(name = "games")
@Getter
@NoArgsConstructor
public class Game {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "season_id")
    private Season season;

    @Column(name = "round_no", nullable = false)
    private int roundNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "home_team_id")
    private Team homeTeam;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "away_team_id")
    private Team awayTeam;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "referee_id")
    private Referee referee;

    @Column(nullable = false)
    private long seed;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private GameStatus status = GameStatus.SCHEDULED;

    @Column(name = "home_score")
    private Integer homeScore;

    @Column(name = "away_score")
    private Integer awayScore;

    private Integer overtimes;

    @Column(name = "played_at")
    private LocalDateTime playedAt;

    public Game(Season season, int roundNo, Team homeTeam, Team awayTeam, Referee referee, long seed) {
        this.season = season;
        this.roundNo = roundNo;
        this.homeTeam = homeTeam;
        this.awayTeam = awayTeam;
        this.referee = referee;
        this.seed = seed;
    }

    public boolean isPlayed() {
        return status == GameStatus.PLAYED;
    }

    /** A game can be played once: a second call is a bug (or a lost race) and is refused. */
    public void markPlayed(int homeScore, int awayScore, int overtimes) {
        if (status == GameStatus.PLAYED) {
            throw new IllegalStateException("Game " + id + " has already been played.");
        }
        if (homeScore == awayScore) {
            throw new IllegalArgumentException("A basketball game cannot end level: " + homeScore + "-" + awayScore);
        }
        this.homeScore = homeScore;
        this.awayScore = awayScore;
        this.overtimes = overtimes;
        this.playedAt = LocalDateTime.now();
        this.status = GameStatus.PLAYED;
    }

    public boolean isHomeWin() {
        return homeScore != null && awayScore != null && homeScore > awayScore;
    }
}
