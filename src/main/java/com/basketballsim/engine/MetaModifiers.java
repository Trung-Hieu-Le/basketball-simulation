package com.basketballsim.engine;

import java.util.EnumMap;
import java.util.Map;

/**
 * Multipliers a {@link SeasonMeta} puts on the engine. Applied identically to both teams, so a meta changes how a
 * match plays out but never who it favours. 1.0 = no change; every value is clamped to [MIN_FACTOR, MAX_FACTOR].
 *
 * <p>All coefficients are in the {@link #TABLE} below: tune a meta by editing its row only. Each meta raises 2-3
 * things and lowers 2-3 things so that none is simply better.
 *
 * <p>Notes: {@code pace} is applied as a whole number of possessions per period ({@code round(25 x pace)}), so
 * 1.05 gives 26 and 1.06 gives 27; and the multipliers are applied after the engine's own clamps, so a derived chance can
 * slightly exceed that clamp's max (except the 3-point share, which is clamped again).
 */
public record MetaModifiers(
        double pace,
        double threePointRate,
        double threePointAccuracy,
        double twoPointAccuracy,
        double turnoverRate,
        double offensiveRebound,
        double foulRate) {

    public static final double MIN_FACTOR = 0.75;
    public static final double MAX_FACTOR = 1.25;

    /** No meta: every factor 1.0, so the engine behaves exactly as it does without this feature. */
    public static final MetaModifiers NEUTRAL = new MetaModifiers(1, 1, 1, 1, 1, 1, 1);

    // ---- Coefficients per meta (edit here) ----
    //                                     pace  3rate 3acc  2acc  tov   oreb  foul
    private static final Map<SeasonMeta, MetaModifiers> TABLE = new EnumMap<>(SeasonMeta.class);

    static {
        TABLE.put(SeasonMeta.BALANCED, NEUTRAL);
        // up: pace, 3-point rate | down: offensive rebounds, foul rate
        TABLE.put(SeasonMeta.PACE_AND_SPACE, new MetaModifiers(1.05, 1.075, 1.00, 1.00, 1.00, 0.95, 0.975));
        // up: 3-point rate, 3-point accuracy | down: 2-point accuracy, offensive rebounds, foul rate
        TABLE.put(SeasonMeta.THREE_POINT_HEAVY, new MetaModifiers(1.00, 1.125, 1.015, 0.985, 1.00, 0.96, 0.96));
        // up: 2-point accuracy, offensive rebounds, foul rate | down: 3-point rate, pace
        TABLE.put(SeasonMeta.INSIDE_PAINT, new MetaModifiers(0.975, 0.90, 1.00, 1.02, 1.00, 1.06, 1.06));
        // up: turnover rate, offensive rebounds | down: pace, 3-point rate, 3-point accuracy
        TABLE.put(SeasonMeta.DEFENSIVE_GRIND, new MetaModifiers(0.96, 0.96, 0.99, 1.00, 1.04, 1.04, 1.00));
        // up: pace, 2-point accuracy, turnover rate | down: offensive rebounds, foul rate
        TABLE.put(SeasonMeta.TRANSITION, new MetaModifiers(1.06, 1.00, 1.00, 1.015, 1.06, 0.94, 0.975));
        // up: 2- and 3-point accuracy | down: turnover rate, pace, foul rate
        TABLE.put(SeasonMeta.BALL_MOVEMENT, new MetaModifiers(0.975, 1.00, 1.015, 1.01, 0.925, 1.00, 0.975));
        // up: foul rate, offensive rebounds, turnover rate | down: pace, 3-point accuracy
        TABLE.put(SeasonMeta.PHYSICAL, new MetaModifiers(0.975, 1.00, 0.985, 1.00, 1.025, 1.05, 1.10));
    }

    /** Fails fast (also when the class loads) on a factor outside [MIN_FACTOR, MAX_FACTOR] instead of hiding a typo. */
    public MetaModifiers {
        check("pace", pace);
        check("threePointRate", threePointRate);
        check("threePointAccuracy", threePointAccuracy);
        check("twoPointAccuracy", twoPointAccuracy);
        check("turnoverRate", turnoverRate);
        check("offensiveRebound", offensiveRebound);
        check("foulRate", foulRate);
    }

    /** Numbers of factors above / below 1.0 (a meta should raise 2-3 things and lower 2-3 things). */
    public int raised() {
        return (int) java.util.stream.DoubleStream.of(factors()).filter(f -> f > 1.0).count();
    }

    public int lowered() {
        return (int) java.util.stream.DoubleStream.of(factors()).filter(f -> f < 1.0).count();
    }

    private double[] factors() {
        return new double[] {pace, threePointRate, threePointAccuracy, twoPointAccuracy,
                turnoverRate, offensiveRebound, foulRate};
    }

    /** @param meta the season meta, or null for none (= neutral) */
    public static MetaModifiers of(SeasonMeta meta) {
        return meta == null ? NEUTRAL : TABLE.getOrDefault(meta, NEUTRAL);
    }

    private static void check(String name, double value) {
        if (!(value >= MIN_FACTOR && value <= MAX_FACTOR)) { // also rejects NaN
            throw new IllegalArgumentException(name + " factor " + value + " is outside ["
                    + MIN_FACTOR + ", " + MAX_FACTOR + "]");
        }
    }
}
