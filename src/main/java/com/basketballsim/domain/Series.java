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
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * A Play-In game (best of 1) or a playoff series (best of 3 in a League season, best of 5 in the Cup knockout). Team slots A and B stay empty until the series
 * that feeds them is finished. Associations are EAGER on purpose: a season has only a few dozen series.
 */
@Entity
@Table(name = "series")
@Getter
@NoArgsConstructor
public class Series {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "season_id")
    private Season season;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private SeriesPhase phase;

    /** null for the cross-conference stages (semifinals, Finals, third place) */
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Conference conference;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private SeriesStage stage = SeriesStage.CONFERENCE;

    @Column(name = "round_no", nullable = false)
    private int roundNo;

    @Column(nullable = false)
    private int slot;

    @Column(name = "best_of", nullable = false)
    private int bestOf;

    @ManyToOne
    @JoinColumn(name = "team_a_id")
    private Team teamA;

    @Column(name = "seed_a")
    private Integer seedA;

    @ManyToOne
    @JoinColumn(name = "team_b_id")
    private Team teamB;

    @Column(name = "seed_b")
    private Integer seedB;

    @ManyToOne
    @JoinColumn(name = "home_court_team_id")
    private Team homeCourtTeam;

    @Column(name = "wins_a", nullable = false)
    private int winsA;

    @Column(name = "wins_b", nullable = false)
    private int winsB;

    @ManyToOne
    @JoinColumn(name = "winner_team_id")
    private Team winner;

    /** A series inside a conference, or (conference null) the Finals. */
    public Series(Season season, SeriesPhase phase, Conference conference, int roundNo, int slot, int bestOf) {
        this(season, phase, conference, conference == null ? SeriesStage.FINAL : SeriesStage.CONFERENCE,
                roundNo, slot, bestOf);
    }

    public Series(Season season, SeriesPhase phase, Conference conference, SeriesStage stage,
                  int roundNo, int slot, int bestOf) {
        this.season = season;
        this.phase = phase;
        this.conference = conference;
        this.stage = stage;
        this.roundNo = roundNo;
        this.slot = slot;
        this.bestOf = bestOf;
    }

    public boolean isReady() {
        return teamA != null && teamB != null;
    }

    public boolean isComplete() {
        return winner != null;
    }

    public int winsNeeded() {
        return bestOf / 2 + 1;
    }

    /** Fills slot A (seed is the team's seed in its conference). Refuses to overwrite a filled slot. */
    public void setTeamA(Team team, int seed) {
        if (teamA != null) {
            throw new IllegalStateException("Slot A of series " + id + " is already filled.");
        }
        this.teamA = team;
        this.seedA = seed;
    }

    public void setTeamB(Team team, int seed) {
        if (teamB != null) {
            throw new IllegalStateException("Slot B of series " + id + " is already filled.");
        }
        this.teamB = team;
        this.seedB = seed;
    }

    public void setHomeCourtTeam(Team team) {
        this.homeCourtTeam = team;
    }

    public int seedOf(Team team) {
        if (team != null && teamA != null && sameTeam(team, teamA)) {
            return seedA;
        }
        if (team != null && teamB != null && sameTeam(team, teamB)) {
            return seedB;
        }
        throw new IllegalArgumentException("Team is not in series " + id);
    }

    public int nextGameNumber() {
        return winsA + winsB + 1;
    }

    /** Counts a game won by one of the two teams; the series is over when someone reaches winsNeeded(). */
    public void recordWin(Team gameWinner) {
        if (isComplete()) {
            throw new IllegalStateException("Series " + id + " is already decided.");
        }
        if (sameTeam(gameWinner, teamA)) {
            winsA++;
        } else if (sameTeam(gameWinner, teamB)) {
            winsB++;
        } else {
            throw new IllegalArgumentException("Team is not in series " + id);
        }
        if (winsA >= winsNeeded()) {
            winner = teamA;
        } else if (winsB >= winsNeeded()) {
            winner = teamB;
        }
    }

    public Team loser() {
        if (!isComplete()) {
            throw new IllegalStateException("Series " + id + " is not decided yet.");
        }
        return sameTeam(winner, teamA) ? teamB : teamA;
    }

    /** The team that hosts game {@code gameNo}: the home-court team, or its opponent, by the usual pattern. */
    public Team hostOfGame(int gameNo) {
        boolean homeCourtHosts = hostsGame(bestOf, gameNo);
        Team other = sameTeam(homeCourtTeam, teamA) ? teamB : teamA;
        return homeCourtHosts ? homeCourtTeam : other;
    }

    public Team opponentOf(Team team) {
        return sameTeam(team, teamA) ? teamB : teamA;
    }

    /**
     * Does the home-court (better) team host game {@code gameNo}? Best of 7 uses the NBA 2-2-1-1-1 pattern
     * (games 1, 2, 5, 7 at the better team), best of 5 uses 2-2-1 (games 1, 2, 5); any other length alternates starting at the better team
     * (so a best-of-1 game is played at the better team).
     */
    public static boolean hostsGame(int bestOf, int gameNo) {
        if (bestOf == 7) {
            return gameNo == 1 || gameNo == 2 || gameNo == 5 || gameNo == 7;
        }
        if (bestOf == 5) {
            return gameNo == 1 || gameNo == 2 || gameNo == 5; // 2-2-1
        }
        return gameNo % 2 == 1;
    }

    /** "4-2" style score, from team A's point of view (A first). */
    public String getScoreText() {
        return winsA + "–" + winsB;
    }

    private static boolean sameTeam(Team x, Team y) {
        if (x == null || y == null) {
            return false;
        }
        return x == y || (x.getId() != null && x.getId().equals(y.getId()));
    }
}
