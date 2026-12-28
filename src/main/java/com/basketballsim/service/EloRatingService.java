package com.basketballsim.service;

import com.basketballsim.domain.Team;
import com.basketballsim.repo.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * ELO ratings (same K factor and formula as football-simulation's EloRatingService). Updated once per played game,
 * in the same transaction as the result; never fed into the match engine.
 */
@Service
public class EloRatingService {

    public static final int K_FACTOR = 28;
    public static final int DEFAULT_ELO = Team.DEFAULT_ELO;

    private final TeamRepository teams;

    public EloRatingService(TeamRepository teams) {
        this.teams = teams;
    }

    public static double expectedScore(int eloA, int eloB) {
        return 1.0 / (1.0 + Math.pow(10.0, (eloB - eloA) / 400.0));
    }

    /** @return {homeChange, awayChange}; the two always sum to 0 (the home change is rounded, the away change is its negative). */
    public static int[] changes(int eloHome, int eloAway, boolean homeWon) {
        double expectedHome = expectedScore(eloHome, eloAway);
        int homeChange = (int) Math.round(K_FACTOR * ((homeWon ? 1.0 : 0.0) - expectedHome));
        return new int[] {homeChange, -homeChange};
    }

    /** Applies one finished game to both teams (entities are managed, so the change is flushed with the game). */
    public void applyResult(Team home, Team away, int homeScore, int awayScore) {
        int[] delta = changes(home.getElo(), away.getElo(), homeScore > awayScore);
        home.setElo(home.getElo() + delta[0]);
        away.setElo(away.getElo() + delta[1]);
    }

    /** Sets every team (also deleted ones) back to {@link #DEFAULT_ELO}. */
    @Transactional
    public void resetAll() {
        for (Team t : teams.findAll()) {
            t.setElo(DEFAULT_ELO);
        }
    }
}
