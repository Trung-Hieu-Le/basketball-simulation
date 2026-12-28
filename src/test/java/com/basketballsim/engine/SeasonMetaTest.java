package com.basketballsim.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SeasonMetaTest {

    private static final TeamRatings A = new TeamRatings("A", 50, 50, 50, 50, 50, 50, 50, 50);
    private static final TeamRatings B = new TeamRatings("B", 50, 50, 50, 50, 50, 50, 50, 50);
    private static final TeamRatings STRONG = new TeamRatings("Strong", 75, 75, 75, 75, 75, 75, 75, 75);
    private static final TeamRatings WEAK = new TeamRatings("Weak", 35, 35, 35, 35, 35, 35, 35, 35);

    private static final int GAMES = 2000;

    private final MatchEngine engine = new MatchEngine();

    private static MatchContext under(SeasonMeta meta) {
        return new MatchContext(null, 0.0, MetaModifiers.of(meta));
    }

    /** Average per-game figures over GAMES matches between two average teams. */
    private record Averages(double pointsPerTeam, double threeShare, double foulsPerTeam) {
    }

    private Averages measure(SeasonMeta meta) {
        double points = 0;
        double fouls = 0;
        double threeShare = 0;
        for (long seed = 0; seed < GAMES; seed++) {
            MatchResult r = engine.simulate(A, B, under(meta), seed);
            points += r.getHomeScore() + r.getAwayScore();
            fouls += r.getHomeBox().getFouls() + r.getAwayBox().getFouls();
            threeShare += (double) (r.getHomeBox().getTpa() + r.getAwayBox().getTpa())
                    / (r.getHomeBox().getFga() + r.getAwayBox().getFga());
        }
        return new Averages(points / GAMES / 2, threeShare / GAMES, fouls / GAMES / 2);
    }

    @Test
    void balancedAndNoMetaPlayTheSameMatch() {
        for (long seed = 0; seed < 200; seed++) {
            MatchResult none = engine.simulate(A, B, MatchContext.neutral(), seed);
            MatchResult balanced = engine.simulate(A, B, under(SeasonMeta.BALANCED), seed);
            MatchResult nullMeta = engine.simulate(A, B, new MatchContext(null, 0.0, null), seed);

            for (MatchResult other : new MatchResult[] {balanced, nullMeta}) {
                assertEquals(none.getHomeScore(), other.getHomeScore(), "seed " + seed);
                assertEquals(none.getAwayScore(), other.getAwayScore(), "seed " + seed);
                assertEquals(none.getHomeQuarters(), other.getHomeQuarters(), "seed " + seed);
                assertEquals(none.getHomeBox().getPossessions(), other.getHomeBox().getPossessions());
                assertEquals(none.getHomeBox().getFouls(), other.getHomeBox().getFouls());
                assertEquals(none.getAwayBox().getTurnovers(), other.getAwayBox().getTurnovers());
            }
        }
    }

    @Test
    void balancedAndMissingMetaAreTheNeutralModifiers() {
        assertSame(MetaModifiers.NEUTRAL, MetaModifiers.of(null));
        assertSame(MetaModifiers.NEUTRAL, MetaModifiers.of(SeasonMeta.BALANCED));
    }

    @Test
    void everyMetaIsDefinedAndRaisesAndLowersTwoToThreeThings() {
        for (SeasonMeta meta : SeasonMeta.values()) {
            MetaModifiers m = MetaModifiers.of(meta); // would have failed at class load on an out-of-range factor
            if (meta == SeasonMeta.BALANCED) {
                assertEquals(0, m.raised());
                assertEquals(0, m.lowered());
                continue;
            }
            assertTrue(m.raised() >= 2 && m.raised() <= 3, meta + " raises " + m.raised());
            assertTrue(m.lowered() >= 2 && m.lowered() <= 3, meta + " lowers " + m.lowered());
        }
    }

    @Test
    void outOfRangeOrNaNFactorsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new MetaModifiers(5, 1, 1, 1, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new MetaModifiers(1, 0.01, 1, 1, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new MetaModifiers(1, 1, Double.NaN, 1, 1, 1, 1));
        new MetaModifiers(MetaModifiers.MIN_FACTOR, MetaModifiers.MAX_FACTOR, 1, 1, 1, 1, 1); // bounds are allowed
    }

    @Test
    void everyMetaKeepsScoringRealisticAndTheStrongerTeamWinning() {
        for (SeasonMeta meta : SeasonMeta.values()) {
            Averages avg = measure(meta);
            assertTrue(avg.pointsPerTeam() > 90 && avg.pointsPerTeam() < 135,
                    meta + " points per team " + avg.pointsPerTeam());

            int strongWins = 0;
            int games = 600;
            for (long seed = 0; seed < games; seed++) {
                MatchResult r = seed % 2 == 0
                        ? engine.simulate(STRONG, WEAK, under(meta), seed)
                        : engine.simulate(WEAK, STRONG, under(meta), seed);
                if (r.getWinnerName().equals("Strong")) {
                    strongWins++;
                }
            }
            assertTrue(strongWins > games * 0.7, meta + ": strong team won " + strongWins + " of " + games);
        }
    }

    @Test
    void metasPushTheirSignatureStatInTheRightDirection() {
        Averages balanced = measure(SeasonMeta.BALANCED);

        assertTrue(measure(SeasonMeta.PACE_AND_SPACE).threeShare() > measure(SeasonMeta.DEFENSIVE_GRIND).threeShare());
        assertTrue(measure(SeasonMeta.THREE_POINT_HEAVY).threeShare() > balanced.threeShare());
        assertTrue(measure(SeasonMeta.INSIDE_PAINT).threeShare() < balanced.threeShare());
        assertTrue(measure(SeasonMeta.PHYSICAL).foulsPerTeam() > balanced.foulsPerTeam());
        assertTrue(measure(SeasonMeta.TRANSITION).pointsPerTeam() > measure(SeasonMeta.DEFENSIVE_GRIND).pointsPerTeam());
    }
}
