package com.basketballsim.engine;

/**
 * Everything that shapes one match besides the two teams: the referee.
 * The effect is multiplicative and symmetric (both teams get the same foul factor), so a referee changes
 * how a match plays out but never who it favours. No referee = exactly neutral (factor 1.0).
 */
public final class MatchContext {

    // ---- Referee: effect at stat 10 (stat 0 = opposite sign, stat 5 = none) ----

    /** foul chance: strict referee = more fouls */
    public static final double STRICTNESS_FOUL = 0.05;

    /** foul chance: referee who lets play go = fewer fouls (applied with a minus sign) */
    public static final double ADVANTAGE_FOUL = 0.03;

    /** foul chance: random per-match swing at consistency 0 (shrinks to 0 at consistency 10) */
    public static final double CONSISTENCY_FOUL_SWING = 0.03;

    /** technical-foul chance: referee quick to whistle technicals */
    public static final double TECHNICAL_TENDENCY = 0.25;

    // ---- Rivalry: effect at full intensity (scaled linearly by intensity 0..1; both teams get the same effect) ----

    /** foul chance: a heated game is more physical */
    public static final double RIVALRY_FOUL = 0.06;

    /** turnover chance: players force plays and lose the ball more often */
    public static final double RIVALRY_TURNOVER = 0.03;

    // ---- Clamps ----
    public static final double MIN_FOUL_FACTOR = 0.88;
    public static final double MAX_FOUL_FACTOR = 1.12;
    public static final double MIN_TECHNICAL_FACTOR = 0.75;
    public static final double MAX_TECHNICAL_FACTOR = 1.25;

    /** Referee ratings, each 0..10 (5 = neutral). */
    public record RefereeStats(int strictness, int advantage, int consistency, int technicalTendency) {
    }

    private final RefereeStats referee;
    private final double jitter;
    private final MetaModifiers meta;
    private final double rivalry;

    /**
     * @param referee referee ratings, or null for a neutral match
     * @param jitter  random per-match noise in -1..1, scaled by the referee's (in)consistency
     */
    public MatchContext(RefereeStats referee, double jitter) {
        this(referee, jitter, MetaModifiers.NEUTRAL);
    }

    /** @param meta season meta multipliers, or null for none (= neutral) */
    public MatchContext(RefereeStats referee, double jitter, MetaModifiers meta) {
        this(referee, jitter, meta, 0.0);
    }

    /** @param rivalry rivalry intensity 0..1 (0 = the two teams are not rivals); refused outside that range */
    public MatchContext(RefereeStats referee, double jitter, MetaModifiers meta, double rivalry) {
        if (!(rivalry >= 0.0 && rivalry <= 1.0)) {
            throw new IllegalArgumentException("Rivalry intensity must be within 0..1: " + rivalry);
        }
        this.referee = referee;
        this.jitter = jitter;
        this.meta = meta == null ? MetaModifiers.NEUTRAL : meta;
        this.rivalry = rivalry;
    }

    public static MatchContext neutral() {
        return new MatchContext(null, 0.0);
    }

    /** Season meta multipliers (never null; neutral when the match has no meta). */
    public MetaModifiers meta() {
        return meta;
    }

    public boolean isRivalry() {
        return rivalry > 0.0;
    }

    /** Multiplier on every turnover chance: 1.0 unless the teams are rivals. */
    public double turnoverFactor() {
        return 1 + RIVALRY_TURNOVER * rivalry;
    }

    /** Multiplier on every foul chance (non-shooting and shooting): referee, then rivalry (not re-clamped). */
    public double foulFactor() {
        return refereeFoulFactor() * (1 + RIVALRY_FOUL * rivalry);
    }

    private double refereeFoulFactor() {
        if (referee == null) {
            return 1.0;
        }
        double factor = (1 + STRICTNESS_FOUL * normalized(referee.strictness()))
                * (1 - ADVANTAGE_FOUL * normalized(referee.advantage()));
        double swing = CONSISTENCY_FOUL_SWING * (1 - normalized(referee.consistency())) / 2;
        factor *= 1 + swing * jitter;
        return clamp(factor, MIN_FOUL_FACTOR, MAX_FOUL_FACTOR);
    }

    /** Technical-foul chance for one possession, given the neutral chance. */
    public double technicalChance(double base) {
        if (referee == null) {
            return base;
        }
        double factor = 1 + TECHNICAL_TENDENCY * normalized(referee.technicalTendency());
        return base * clamp(factor, MIN_TECHNICAL_FACTOR, MAX_TECHNICAL_FACTOR);
    }

    /** Stat mapped from 0..10 to -1..+1 (5 = exactly neutral). */
    static double normalized(int value) {
        return clamp((value - 5) / 5.0, -1.0, 1.0);
    }

    static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
