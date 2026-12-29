package com.basketballsim.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

/**
 * Team-level, possession-based match simulation (no players).
 *
 * One possession: technical foul? -> turnover? -> non-shooting foul (bonus free throws once the defence is over the
 * team-foul limit, otherwise side-out) -> shot type (2 or 3) -> shooting foul (free throws) -> make / miss -> rebound.
 * Because there are no players, nobody fouls out: every foul either gives free throws or is a side-out.
 * Same seed + same inputs = same match.
 */
public final class MatchEngine {

    // ---- Match structure ----
    public static final int QUARTERS = 4;
    /** possessions per team per quarter (about 100 per team per game, like the NBA) */
    public static final int POSSESSIONS_PER_QUARTER = 25;
    public static final int POSSESSIONS_PER_OVERTIME = 10;
    public static final int MAX_OVERTIMES = 10;
    /** offensive-rebound chain cap inside one possession */
    private static final int MAX_EXTRA_SHOTS = 4;

    // ---- Fouls ----
    /** Team fouls in a period above which a defensive non-shooting foul gives free throws (NBA: bonus on the 5th). */
    public static final int BONUS_FOUL_LIMIT = 4;
    public static final int BONUS_FREE_THROWS = 2;
    public static final int FREE_THROWS_TWO_POINT_FOUL = 2;
    public static final int FREE_THROWS_THREE_POINT_FOUL = 3;
    public static final double NON_SHOOTING_FOUL_BASE = 0.105;
    public static final double SHOOTING_FOUL_TWO = 0.15;
    public static final double SHOOTING_FOUL_THREE = 0.03;
    public static final double TECHNICAL_FOUL_BASE = 0.004;
    /** foul chance x (1 + this x (50 - defence discipline) / 50) */
    public static final double DISCIPLINE_FOUL_WEIGHT = 0.33;
    public static final double MIN_DISCIPLINE_FACTOR = 0.5;
    public static final double MAX_DISCIPLINE_FACTOR = 1.5;

    // ---- Turnovers ----
    public static final double TURNOVER_BASE = 0.125;
    /** turnover chance change per 100 points of the defence's perimeterDefense above 50 (kept small: it also guards the 3-point line) */
    public static final double TURNOVER_DEFENCE_WEIGHT = 0.005;
    /** turnover chance change per 100 points of the offence's ball-handling score (0.6 ballSecurity + 0.4 playmaking) below 50 */
    public static final double TURNOVER_OFFENCE_WEIGHT = 0.11;
    public static final double TURNOVER_MIN = 0.06;
    public static final double TURNOVER_MAX = 0.22;

    // ---- Shot selection and shooting ----
    public static final double THREE_SHARE_BASE = 0.38;
    public static final double THREE_SHARE_WEIGHT = 0.20;
    public static final double THREE_SHARE_MIN = 0.20;
    public static final double THREE_SHARE_MAX = 0.60;
    public static final double TWO_MAKE_BASE = 0.505;
    public static final double THREE_MAKE_BASE = 0.355;
    /** make chance change per 100 points of the attacking score above 50 (scoring/shooting + playmaking mix) */
    public static final double MAKE_ATTACK_WEIGHT = 0.115;
    /** make chance change per 100 points of the defending rating (perimeter or interior) above 50 */
    public static final double MAKE_DEFENCE_WEIGHT = 0.095;
    /** share of the attacking rating that comes from playmaking (assists), the rest is scoring/shooting */
    public static final double PLAYMAKING_SHARE = 0.18;
    public static final double MAKE_MIN = 0.25;
    public static final double MAKE_MAX = 0.75;
    /** small, symmetric: +/- this on make chance for the home side / away side */
    public static final double HOME_EDGE = 0.001;

    // ---- Free throws ----
    public static final double FREE_THROW_BASE = 0.78;
    public static final double FREE_THROW_SHOOTING_WEIGHT = 0.035;
    public static final double FREE_THROW_MIN = 0.60;
    public static final double FREE_THROW_MAX = 0.90;

    // ---- Rebounds ----
    public static final double OFFENSIVE_REBOUND_BASE = 0.215;
    public static final double OFFENSIVE_REBOUND_WEIGHT = 0.09;
    public static final double OFFENSIVE_REBOUND_MIN = 0.12;
    public static final double OFFENSIVE_REBOUND_MAX = 0.45;

    private enum Next { ENDED, OFFENSIVE_REBOUND }

    private static final class Side {
        final TeamRatings ratings;
        final TeamBox box = new TeamBox();
        final boolean home;
        int periodFouls;

        Side(TeamRatings ratings, boolean home) {
            this.ratings = ratings;
            this.home = home;
        }
    }

    public MatchResult simulate(TeamRatings home, TeamRatings away, MatchContext context, long seed) {
        RandomGenerator rng = new SplittableRandom(seed);
        Side h = new Side(home, true);
        Side a = new Side(away, false);
        List<Integer> homeQuarters = new ArrayList<>();
        List<Integer> awayQuarters = new ArrayList<>();

        for (int q = 0; q < QUARTERS; q++) {
            playPeriod(h, a, POSSESSIONS_PER_QUARTER, context, rng, homeQuarters, awayQuarters);
        }

        int overtimes = 0;
        while (h.box.points == a.box.points && overtimes < MAX_OVERTIMES) {
            playPeriod(h, a, POSSESSIONS_PER_OVERTIME, context, rng, homeQuarters, awayQuarters);
            overtimes++;
        }

        if (h.box.points == a.box.points) {
            // Practically unreachable: break a tie after MAX_OVERTIMES with one point by coin flip.
            Side winner = rng.nextBoolean() ? h : a;
            winner.box.points++;
            List<Integer> list = winner.home ? homeQuarters : awayQuarters;
            list.set(list.size() - 1, list.get(list.size() - 1) + 1);
        }

        return new MatchResult(home.name(), away.name(), h.box, a.box, homeQuarters, awayQuarters, overtimes, seed);
    }

    private void playPeriod(Side h, Side a, int possessions, MatchContext ctx, RandomGenerator rng,
                            List<Integer> homeQuarters, List<Integer> awayQuarters) {
        h.periodFouls = 0;
        a.periodFouls = 0;
        int homeStart = h.box.points;
        int awayStart = a.box.points;
        // Season meta pace: same count for both teams (factor 1.0 leaves the count untouched).
        int count = Math.max(1, (int) Math.round(possessions * ctx.meta().pace()));
        for (int i = 0; i < count; i++) {
            possession(h, a, ctx, rng);
            possession(a, h, ctx, rng);
        }
        homeQuarters.add(h.box.points - homeStart);
        awayQuarters.add(a.box.points - awayStart);
    }

    private void possession(Side off, Side def, MatchContext ctx, RandomGenerator rng) {
        off.box.possessions++;

        if (rng.nextDouble() < ctx.technicalChance(TECHNICAL_FOUL_BASE)) {
            def.box.technicals++;
            shootFreeThrows(off, 1, rng); // one free throw, offence keeps the ball
        }

        int chain = 0;
        while (attempt(off, def, ctx, rng) == Next.OFFENSIVE_REBOUND && ++chain <= MAX_EXTRA_SHOTS) {
            // offensive rebound: same possession continues
        }
    }

    private Next attempt(Side off, Side def, MatchContext ctx, RandomGenerator rng) {
        TeamRatings o = off.ratings;
        TeamRatings d = def.ratings;

        double turnover = MatchContext.clamp(
                TURNOVER_BASE + (TURNOVER_DEFENCE_WEIGHT * (d.perimeterDefense() - 50)
                        - TURNOVER_OFFENCE_WEIGHT * (0.6 * o.ballSecurity() + 0.4 * o.playmaking() - 50)) / 100.0,
                TURNOVER_MIN, TURNOVER_MAX) * ctx.meta().turnoverRate() * ctx.turnoverFactor();
        if (rng.nextDouble() < turnover) {
            off.box.turnovers++;
            return Next.ENDED;
        }

        double foulFactor = ctx.foulFactor() * ctx.meta().foulRate() * disciplineFactor(d);

        if (rng.nextDouble() < NON_SHOOTING_FOUL_BASE * foulFactor) {
            commitFoul(def);
            if (def.periodFouls > BONUS_FOUL_LIMIT) {
                return freeThrows(off, def, BONUS_FREE_THROWS, ctx, rng);
            }
            // below the limit: side-out, the possession simply continues
        }

        boolean three = rng.nextDouble() < threeShare(o, ctx);
        double make = makeChance(off, def, three, ctx);
        double shootingFoul = (three ? SHOOTING_FOUL_THREE : SHOOTING_FOUL_TWO) * foulFactor;

        if (rng.nextDouble() < shootingFoul) {
            commitFoul(def);
            if (rng.nextDouble() < make) {
                recordFieldGoal(off, three, true); // and-one: the basket counts, plus one free throw
                return freeThrows(off, def, 1, ctx, rng);
            }
            return freeThrows(off, def, three ? FREE_THROWS_THREE_POINT_FOUL : FREE_THROWS_TWO_POINT_FOUL, ctx, rng);
        }

        if (rng.nextDouble() < make) {
            recordFieldGoal(off, three, true);
            return Next.ENDED;
        }
        recordFieldGoal(off, three, false);
        return rebound(off, def, ctx, rng);
    }

    private double disciplineFactor(TeamRatings defence) {
        return MatchContext.clamp(
                1 + DISCIPLINE_FOUL_WEIGHT * (50 - defence.discipline()) / 50.0,
                MIN_DISCIPLINE_FACTOR, MAX_DISCIPLINE_FACTOR);
    }

    private double threeShare(TeamRatings off, MatchContext ctx) {
        double share = MatchContext.clamp(
                THREE_SHARE_BASE + THREE_SHARE_WEIGHT * (off.outsideShooting() - off.insideScoring()) / 100.0,
                THREE_SHARE_MIN, THREE_SHARE_MAX);
        return MatchContext.clamp(share * ctx.meta().threePointRate(), THREE_SHARE_MIN, THREE_SHARE_MAX);
    }

    private double makeChance(Side off, Side def, boolean three, MatchContext ctx) {
        TeamRatings o = off.ratings;
        TeamRatings d = def.ratings;
        double attack = (1 - PLAYMAKING_SHARE) * (three ? o.outsideShooting() : o.insideScoring())
                + PLAYMAKING_SHARE * o.playmaking();
        double defence = three ? d.perimeterDefense() : d.interiorDefense();
        double base = three ? THREE_MAKE_BASE : TWO_MAKE_BASE;
        double chance = base + (MAKE_ATTACK_WEIGHT * (attack - 50) - MAKE_DEFENCE_WEIGHT * (defence - 50)) / 100.0 + (off.home ? HOME_EDGE : -HOME_EDGE);
        double accuracy = three ? ctx.meta().threePointAccuracy() : ctx.meta().twoPointAccuracy();
        return MatchContext.clamp(chance * accuracy, MAKE_MIN, MAKE_MAX);
    }

    private void recordFieldGoal(Side off, boolean three, boolean made) {
        off.box.fga++;
        if (three) {
            off.box.tpa++;
        }
        if (made) {
            off.box.fgm++;
            off.box.points += three ? 3 : 2;
            if (three) {
                off.box.tpm++;
            }
        }
    }

    private void commitFoul(Side def) {
        def.box.fouls++;
        def.periodFouls++;
    }

    /** Free throws that end the possession when the last one is made, otherwise the rebound is contested. */
    private Next freeThrows(Side off, Side def, int count, MatchContext ctx, RandomGenerator rng) {
        boolean lastMade = shootFreeThrows(off, count, rng);
        return lastMade ? Next.ENDED : rebound(off, def, ctx, rng);
    }

    /** @return whether the last free throw was made */
    private boolean shootFreeThrows(Side off, int count, RandomGenerator rng) {
        double chance = MatchContext.clamp(
                FREE_THROW_BASE + FREE_THROW_SHOOTING_WEIGHT * (off.ratings.outsideShooting() - 50) / 100.0,
                FREE_THROW_MIN, FREE_THROW_MAX);
        boolean made = false;
        for (int i = 0; i < count; i++) {
            off.box.fta++;
            made = rng.nextDouble() < chance;
            if (made) {
                off.box.ftm++;
                off.box.points++;
            }
        }
        return made;
    }

    private Next rebound(Side off, Side def, MatchContext ctx, RandomGenerator rng) {
        double offensive = MatchContext.clamp(
                OFFENSIVE_REBOUND_BASE + OFFENSIVE_REBOUND_WEIGHT
                        * (off.ratings.rebounding() - def.ratings.rebounding()) / 100.0,
                OFFENSIVE_REBOUND_MIN, OFFENSIVE_REBOUND_MAX) * ctx.meta().offensiveRebound();
        if (rng.nextDouble() < offensive) {
            off.box.oreb++;
            return Next.OFFENSIVE_REBOUND;
        }
        def.box.dreb++;
        return Next.ENDED;
    }
}
