package com.basketballsim.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RivalryTest {

    private static final TeamRatings A = new TeamRatings("A", 50, 50, 50, 50, 50, 50, 50, 50);
    private static final TeamRatings B = new TeamRatings("B", 50, 50, 50, 50, 50, 50, 50, 50);

    @Test
    void noRivalryChangesNothing() {
        MatchContext none = new MatchContext(null, 0.0, MetaModifiers.NEUTRAL, 0.0);
        assertFalse(none.isRivalry());
        assertEquals(1.0, none.foulFactor());
        assertEquals(1.0, none.turnoverFactor());
    }

    @Test
    void fullRivalryUsesTheConstantsAtTheTopOfMatchContext() {
        MatchContext full = new MatchContext(null, 0.0, MetaModifiers.NEUTRAL, 1.0);
        assertTrue(full.isRivalry());
        assertEquals(1 + MatchContext.RIVALRY_FOUL, full.foulFactor(), 1e-12);
        assertEquals(1 + MatchContext.RIVALRY_TURNOVER, full.turnoverFactor(), 1e-12);

        MatchContext half = new MatchContext(null, 0.0, MetaModifiers.NEUTRAL, 0.5);
        assertEquals(1 + MatchContext.RIVALRY_FOUL / 2, half.foulFactor(), 1e-12);
    }

    @Test
    void intensityOutsideZeroToOneIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new MatchContext(null, 0.0, null, -0.1));
        assertThrows(IllegalArgumentException.class, () -> new MatchContext(null, 0.0, null, 1.1));
        assertThrows(IllegalArgumentException.class, () -> new MatchContext(null, 0.0, null, Double.NaN));
    }

    @Test
    void zeroRivalryGivesTheSameMatchAsBefore() {
        MatchEngine engine = new MatchEngine();
        for (long seed = 0; seed < 20; seed++) {
            MatchResult old = engine.simulate(A, B, MatchContext.neutral(), seed);
            MatchResult zero = engine.simulate(A, B, new MatchContext(null, 0.0, null, 0.0), seed);
            assertEquals(old.getHomeScore(), zero.getHomeScore(), "seed " + seed);
            assertEquals(old.getAwayScore(), zero.getAwayScore(), "seed " + seed);
        }
    }

    /**
     * Statistical check, not exact: 2000 games each way. The expected gap is about 6% of fouls and 3% of turnovers
     * (several standard deviations at this sample size), but the threshold has never been run: if it is flaky,
     * raise the number of games rather than loosening the assertion.
     */
    @Test
    void rivalryMeansMoreFoulsAndTurnovers() {
        MatchEngine engine = new MatchEngine();
        MatchContext rivals = new MatchContext(null, 0.0, MetaModifiers.NEUTRAL, 1.0);
        long foulsNeutral = 0;
        long foulsRivals = 0;
        long turnoversNeutral = 0;
        long turnoversRivals = 0;
        for (long seed = 0; seed < 2000; seed++) {
            MatchResult n = engine.simulate(A, B, MatchContext.neutral(), seed);
            MatchResult r = engine.simulate(A, B, rivals, seed);
            foulsNeutral += n.getHomeBox().fouls + n.getAwayBox().fouls;
            foulsRivals += r.getHomeBox().fouls + r.getAwayBox().fouls;
            turnoversNeutral += n.getHomeBox().turnovers + n.getAwayBox().turnovers;
            turnoversRivals += r.getHomeBox().turnovers + r.getAwayBox().turnovers;
        }
        assertTrue(foulsRivals > foulsNeutral, foulsRivals + " vs " + foulsNeutral);
        assertTrue(turnoversRivals > turnoversNeutral, turnoversRivals + " vs " + turnoversNeutral);
    }
}
