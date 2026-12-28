package com.basketballsim.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** One game of a Play-In or playoff series. Created and played in the same step; the seed makes it replayable. */
@Entity
@Table(name = "series_games")
@Getter
@NoArgsConstructor
public class SeriesGame {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "series_id")
    private Series series;

    @Column(name = "game_no", nullable = false)
    private int gameNo;

    @ManyToOne(optional = false)
    @JoinColumn(name = "home_team_id")
    private Team homeTeam;

    @ManyToOne(optional = false)
    @JoinColumn(name = "away_team_id")
    private Team awayTeam;

    @ManyToOne(optional = false)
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

    public SeriesGame(Series series, int gameNo, Team homeTeam, Team awayTeam, Referee referee, long seed) {
        this.series = series;
        this.gameNo = gameNo;
        this.homeTeam = homeTeam;
        this.awayTeam = awayTeam;
        this.referee = referee;
        this.seed = seed;
    }

    public boolean isPlayed() {
        return status == GameStatus.PLAYED;
    }

    public boolean isHomeWin() {
        return homeScore != null && awayScore != null && homeScore > awayScore;
    }

    public Team winnerTeam() {
        return isHomeWin() ? homeTeam : awayTeam;
    }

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
}
