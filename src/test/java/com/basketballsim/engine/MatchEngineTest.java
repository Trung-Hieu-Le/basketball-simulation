package com.basketballsim.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MatchEngineTest {

    private static final TeamRatings AVERAGE_A = new TeamRatings("A", 50, 50, 50, 50, 50, 50, 50, 50);
    private static final TeamRatings AVERAGE_B = new TeamRatings("B", 50, 50, 50, 50, 50, 50, 50, 50);
    private static final TeamRatings STRONG = new TeamRatings("Strong", 75, 75, 75, 75, 75, 75, 75, 75);
    private static final TeamRatings WEAK = new TeamRatings("Weak", 35, 35, 35, 35, 35, 35, 35, 35);

    private final MatchEngine engine = new MatchEngine();

    @Test
    void sameSeedGivesTheSameMatch() {
        MatchResult first = engine.simulate(AVERAGE_A, AVERAGE_B, MatchContext.neutral(), 42L);
        MatchResult second = engine.simulate(AVERAGE_A, AVERAGE_B, MatchContext.neutral(), 42L);

        assertEquals(first.getHomeScore(), second.getHomeScore());
        assertEquals(first.getAwayScore(), second.getAwayScore());
        assertEquals(first.getHomeQuarters(), second.getHomeQuarters());
    }

    @Test
    void aMatchAlwaysHasAWinnerAndQuarterPointsAddUp() {
        for (long seed = 0; seed < 300; seed++) {
            MatchResult r = engine.simulate(AVERAGE_A, AVERAGE_B, MatchContext.neutral(), seed);

            assertNotEquals(r.getHomeScore(), r.getAwayScore(), "seed " + seed);
            assertEquals(r.getHomeScore(), r.getHomeQuarters().stream().mapToInt(Integer::intValue).sum());
            assertEquals(r.getAwayScore(), r.getAwayQuarters().stream().mapToInt(Integer::intValue).sum());
            assertEquals(MatchEngine.QUARTERS + r.getOvertimes(), r.getHomeQuarters().size());
        }
    }

    @Test
    void averageTeamsScoreLikeABasketballGame() {
        int games = 300;
        double points = 0;
        double fouls = 0;
        double threePointShare = 0;
        for (long seed = 0; seed < games; seed++) {
            MatchResult r = engine.simulate(AVERAGE_A, AVERAGE_B, MatchContext.neutral(), seed);
            points += r.getHomeScore() + r.getAwayScore();
            fouls += r.getHomeBox().getFouls() + r.getAwayBox().getFouls();
            threePointShare += (double) (r.getHomeBox().getTpa() + r.getAwayBox().getTpa())
                    / (r.getHomeBox().getFga() + r.getAwayBox().getFga());
        }
        double pointsPerTeam = points / games / 2;
        double foulsPerTeam = fouls / games / 2;

        assertTrue(pointsPerTeam > 95 && pointsPerTeam < 130, "points per team " + pointsPerTeam);
        assertTrue(foulsPerTeam > 14 && foulsPerTeam < 26, "fouls per team " + foulsPerTeam);
        double share = threePointShare / games;
        assertTrue(share > 0.30 && share < 0.46, "three-point attempt share " + share);
    }

    @Test
    void strongerTeamWinsMostGames() {
        int strongWins = 0;
        int games = 300;
        for (long seed = 0; seed < games; seed++) {
            // Alternate home court so the small home edge cannot decide the result.
            MatchResult r = seed % 2 == 0
                    ? engine.simulate(STRONG, WEAK, MatchContext.neutral(), seed)
                    : engine.simulate(WEAK, STRONG, MatchContext.neutral(), seed);
            String winner = r.getWinnerName();
            if (winner.equals("Strong")) {
                strongWins++;
            }
        }
        assertTrue(strongWins > games * 0.8, "strong team won " + strongWins + " of " + games);
    }

    @Test
    void homeCourtIsAtMostASmallEdge() {
        int homeWins = 0;
        int games = 600;
        for (long seed = 0; seed < games; seed++) {
            if (engine.simulate(AVERAGE_A, AVERAGE_B, MatchContext.neutral(), seed).isHomeWin()) {
                homeWins++;
            }
        }
        double rate = homeWins / (double) games;
        assertTrue(rate > 0.45 && rate < 0.62, "home win rate " + rate);
    }

    @Test
    void strictRefereeCallsMoreFoulsThanLenientOne() {
        MatchContext.RefereeStats strict = new MatchContext.RefereeStats(10, 0, 10, 5);
        MatchContext.RefereeStats lenient = new MatchContext.RefereeStats(0, 10, 10, 5);
        int games = 300;
        double strictFouls = 0;
        double lenientFouls = 0;
        for (long seed = 0; seed < games; seed++) {
            MatchResult s = engine.simulate(AVERAGE_A, AVERAGE_B, new MatchContext(strict, 0), seed);
            MatchResult l = engine.simulate(AVERAGE_A, AVERAGE_B, new MatchContext(lenient, 0), seed);
            strictFouls += s.getHomeBox().getFouls() + s.getAwayBox().getFouls();
            lenientFouls += l.getHomeBox().getFouls() + l.getAwayBox().getFouls();
        }
        assertTrue(strictFouls > lenientFouls, "strict " + strictFouls + " vs lenient " + lenientFouls);
    }

    @Test
    void defaultRefereeStatsAreExactlyNeutral() {
        MatchContext neutralStats = new MatchContext(new MatchContext.RefereeStats(5, 5, 10, 5), 0.7);

        assertEquals(1.0, neutralStats.foulFactor(), 1e-12);
        assertEquals(1.0, MatchContext.neutral().foulFactor(), 1e-12);
        assertEquals(MatchEngine.TECHNICAL_FOUL_BASE, neutralStats.technicalChance(MatchEngine.TECHNICAL_FOUL_BASE), 1e-12);
    }

    @Test
    void refereeFactorsStayWithinTheirClamp() {
        MatchContext extreme = new MatchContext(new MatchContext.RefereeStats(10, 0, 0, 10), 1.0);

        assertTrue(extreme.foulFactor() <= MatchContext.MAX_FOUL_FACTOR);
        assertTrue(extreme.foulFactor() >= MatchContext.MIN_FOUL_FACTOR);
    }
}
