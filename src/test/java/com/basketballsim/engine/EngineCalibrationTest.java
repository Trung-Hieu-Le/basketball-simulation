package com.basketballsim.engine;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Two league-average teams, neutral context: the league averages must stay close to recent NBA figures
 * (per team per game: ~114 points, ~47% FG, ~36% 3P, ~35 three-point attempts, ~22 FTA, ~78% FT, ~10.5 offensive
 * rebounds, ~13.5 turnovers, ~19.5 fouls, ~100 possessions). The ranges are deliberately wide: this guards against
 * a constant being changed by mistake, it is not a precision target. Retune the constants at the top of MatchEngine
 * if it fails after an intended engine change.
 */
class EngineCalibrationTest {

    private static final TeamRatings AVERAGE_A = new TeamRatings("A", 50, 50, 50, 50, 50, 50, 50, 50);
    private static final TeamRatings AVERAGE_B = new TeamRatings("B", 50, 50, 50, 50, 50, 50, 50, 50);
    private static final int GAMES = 3000;

    @Test
    void averageTeamsLookLikeTheNba() {
        MatchEngine engine = new MatchEngine();
        double points = 0, fgm = 0, fga = 0, tpm = 0, tpa = 0, ftm = 0, fta = 0, oreb = 0, turnovers = 0, fouls = 0,
                possessions = 0;
        for (long seed = 1; seed <= GAMES; seed++) {
            MatchResult r = engine.simulate(AVERAGE_A, AVERAGE_B, MatchContext.neutral(), seed);
            for (TeamBox b : new TeamBox[] {r.getHomeBox(), r.getAwayBox()}) {
                points += b.points;
                fgm += b.fgm;
                fga += b.fga;
                tpm += b.tpm;
                tpa += b.tpa;
                ftm += b.ftm;
                fta += b.fta;
                oreb += b.oreb;
                turnovers += b.turnovers;
                fouls += b.fouls;
                possessions += b.possessions;
            }
        }
        double teams = GAMES * 2.0;
        assertBetween("points", points / teams, 110, 118);
        assertBetween("FG%", fgm / fga, 0.455, 0.490);
        assertBetween("3P%", tpm / tpa, 0.340, 0.380);
        assertBetween("3PA per team", tpa / teams, 31, 39);
        assertBetween("FT%", ftm / fta, 0.75, 0.81);
        assertBetween("FTA per team", fta / teams, 19, 24.5);
        assertBetween("offensive rebounds", oreb / teams, 9.0, 12.5);
        assertBetween("turnovers", turnovers / teams, 12.0, 15.5);
        assertBetween("fouls", fouls / teams, 18.0, 22.0);
        assertBetween("possessions", possessions / teams, 98, 103);
    }

    /**
     * Sensitivity: a team that is 10 points better on every rating should win clearly more often but not nearly
     * always (an NBA team about +5 points per game wins ~65%). Home court alternates so it cannot decide the result.
     */
    @Test
    void aTenPointRatingEdgeIsWorthRoughlyTwoThirdsOfGames() {
        MatchEngine engine = new MatchEngine();
        TeamRatings better = new TeamRatings("Better", 55, 55, 55, 55, 55, 55, 55, 55);
        TeamRatings worse = new TeamRatings("Worse", 45, 45, 45, 45, 45, 45, 45, 45);
        int games = 4000;
        int betterWins = 0;
        for (long seed = 1; seed <= games; seed++) {
            MatchResult r = seed % 2 == 0
                    ? engine.simulate(better, worse, MatchContext.neutral(), seed)
                    : engine.simulate(worse, better, MatchContext.neutral(), seed);
            if (r.getWinnerName().equals("Better")) {
                betterWins++;
            }
        }
        assertBetween("win rate of the +10 team", betterWins / (double) games, 0.58, 0.74);
    }

    private static void assertBetween(String what, double value, double min, double max) {
        assertTrue(value >= min && value <= max, what + " = " + value + ", expected " + min + ".." + max);
    }
}
