import com.basketballsim.engine.MatchContext;
import com.basketballsim.engine.MatchEngine;
import com.basketballsim.engine.MetaModifiers;
import com.basketballsim.engine.SeasonMeta;
import com.basketballsim.engine.TeamRatings;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.IntStream;

/**
 * Sweeps ONE rating at a time ("mono" team: that rating = v, the other seven = baseline) against an all-baseline team
 * and reports the win rate, so the eight ratings can be compared for how much they are worth.
 * Read-only: it only calls MatchEngine.simulate, nothing is stored and the engine is not touched.
 *
 * Run (no local JDK needed):  scripts/stat-contribution.sh [games_per_pair] [baseline] [min] [max] [meta|ALL] [step]
 * Defaults: 4000 games, baseline 50, sweep 20..90, meta BALANCED, step 5.
 * Games alternate home/away and use the same seeds for every tier (common random numbers = less noise).
 */
public final class StatContribution {

    private static final String[] STATS = {"insideScoring", "outsideShooting", "playmaking", "ballSecurity",
            "rebounding", "perimeterDefense", "interiorDefense", "discipline"};
    private static final String[] ROLES = {
            "2-point make chance (80% of attack on 2s); sets how many 3s are taken (inside vs outside)",
            "3-point make chance (80% of attack on 3s); free-throw %; sets how many 3s are taken",
            "20% of attack on every shot; 40% of the turnover-avoid score",
            "60% of the turnover-avoid score (own turnovers only)",
            "offensive AND defensive rebound chance (counts on both ends)",
            "defends 3s (full weight); forces turnovers",
            "defends 2s (full weight)",
            "fewer fouls committed by this team's defence (more free throws for the opponent otherwise)"};
    /** offence = what the ratings do while this team has the ball; the rest shape what the OPPONENT does. */
    private static final boolean[] OFFENCE = {true, true, true, true, false, false, false, false};
    /** a stat counts as HIGH / LOW impact when its slope is this far from the average slope */
    private static final double HIGH_FACTOR = 1.35;
    private static final double LOW_FACTOR = 0.65;

    private static final MatchEngine ENGINE = new MatchEngine();

    private StatContribution() {
    }

    public static void main(String[] args) {
        int games = intArg(args, 0, 4000);
        int baseline = intArg(args, 1, 50);
        int min = intArg(args, 2, 20);
        int max = intArg(args, 3, 90);
        String metaArg = args.length > 4 ? args[4].toUpperCase() : "BALANCED";
        int step = intArg(args, 5, 5);
        if (games < 2 || min < 1 || max > 100 || min >= max || baseline < min || baseline > max || step < 1) {
            System.err.println("Usage: [games>=2] [baseline] [min>=1] [max<=100] [meta|ALL] [step]  (min <= baseline <= max)");
            System.exit(2);
        }
        List<Integer> tiers = tiers(min, max, baseline, step);

        if (metaArg.equals("ALL")) {
            System.out.printf("=== SLOPE (win-rate points per +1 rating, %d..%d) PER META | %d games/pair ===%n", min, max, games);
            System.out.printf("%-18s", "Meta");
            for (String s : STATS) {
                System.out.printf(" | %8.8s", s);
            }
            System.out.println();
            for (SeasonMeta meta : SeasonMeta.values()) {
                double[] slopes = measure(meta, games, baseline, tiers).slopes;
                System.out.printf("%-18s", meta.name());
                for (double v : slopes) {
                    System.out.printf(" | %8.3f", v);
                }
                System.out.println();
            }
            return;
        }
        SeasonMeta meta;
        try {
            meta = SeasonMeta.valueOf(metaArg);
        } catch (IllegalArgumentException e) {
            System.err.println("Unknown meta " + metaArg + ". Use ALL or one of: " + java.util.Arrays.toString(SeasonMeta.values()));
            System.exit(2);
            return;
        }
        report(meta, games, baseline, min, max, tiers);
    }

    // ------------------------------------------------------------------ measuring

    private record Result(double reference, double[][] win, double[] slopes) {
    }

    private static Result measure(SeasonMeta meta, int games, int baseline, List<Integer> tiers) {
        MatchContext ctx = new MatchContext(null, 0.0, MetaModifiers.of(meta));
        TeamRatings balanced = team("Balanced", baselineArray(baseline));
        double reference = winRate(balanced, balanced, ctx, games);
        double[][] win = new double[STATS.length][tiers.size()];
        double[] slopes = new double[STATS.length];
        for (int s = 0; s < STATS.length; s++) {
            for (int t = 0; t < tiers.size(); t++) {
                int[] r = baselineArray(baseline);
                r[s] = tiers.get(t);
                win[s][t] = winRate(team("Mono-" + STATS[s], r), balanced, ctx, games);
            }
            double span = tiers.get(tiers.size() - 1) - tiers.get(0);
            slopes[s] = (win[s][tiers.size() - 1] - win[s][0]) / span;
        }
        return new Result(reference, win, slopes);
    }

    /** Win % of {@code a} against {@code b}; a is at home in even games and away in odd games. */
    private static double winRate(TeamRatings a, TeamRatings b, MatchContext ctx, int games) {
        long wins = IntStream.range(0, games).parallel().filter(i -> {
            boolean home = i % 2 == 0;
            var r = home ? ENGINE.simulate(a, b, ctx, i) : ENGINE.simulate(b, a, ctx, i);
            return home == r.isHomeWin();
        }).count();
        return wins * 100.0 / games;
    }

    // ------------------------------------------------------------------ report

    private static void report(SeasonMeta meta, int games, int baseline, int min, int max, List<Integer> tiers) {
        Result res = measure(meta, games, baseline, tiers);
        int n = STATS.length;
        int last = tiers.size() - 1;
        int baseIdx = tiers.indexOf(baseline);

        System.out.printf("=== STAT CONTRIBUTION SWEEP (%d..%d) vs all-%d | meta %s ===%n", min, max, baseline, meta.getDisplayName());
        System.out.printf("Games per pair: %d (alternating home/away, same seeds for every tier)%n", games);
        System.out.printf("Balanced vs Balanced: win %.1f%% (should be about 50)%n", res.reference);
        System.out.println("Win% = the mono team's wins; no draws exist in basketball. Std error at 50% is about "
                + String.format("%.1f", Math.sqrt(0.25 / games) * 100) + " pp.\n");

        double[] range = new double[n];
        double[] floor = new double[n];
        double[] upside = new double[n];
        double posRange = 0;
        for (int s = 0; s < n; s++) {
            range[s] = res.win[s][last] - res.win[s][0];
            floor[s] = res.win[s][baseIdx] - res.win[s][0];
            upside[s] = res.win[s][last] - res.win[s][baseIdx];
            posRange += Math.max(0, range[s]);
        }
        double avgSlope = java.util.Arrays.stream(res.slopes).average().orElse(0);

        System.out.println("=== WIN% AT KEY TIERS ===");
        System.out.printf("%-17s | %6d | %6d | %6d | %7s | %7s | %8s | %6s%n", "Stat", min, baseline, max,
                "floor", "upside", "slope/pt", "share");
        System.out.println("-".repeat(86));
        for (int s = 0; s < n; s++) {
            System.out.printf("%-17s | %6.1f | %6.1f | %6.1f | %+7.1f | %+7.1f | %8.3f | %5.1f%%%n", STATS[s],
                    res.win[s][0], res.win[s][baseIdx], res.win[s][last], floor[s], upside[s], res.slopes[s],
                    posRange > 0 ? Math.max(0, range[s]) / posRange * 100 : 0);
        }
        System.out.println("floor = win%(baseline) - win%(min), upside = win%(max) - win%(baseline), share = share of positive range");

        System.out.println("\n=== RANKING BY SLOPE (win-rate points per +1 rating) ===");
        List<Integer> order = new ArrayList<>();
        for (int s = 0; s < n; s++) {
            order.add(s);
        }
        order.sort((x, y) -> Double.compare(res.slopes[y], res.slopes[x]));
        StringBuilder sb = new StringBuilder();
        for (int s : order) {
            sb.append(sb.length() == 0 ? "" : " > ").append(String.format("%s (%.3f)", STATS[s], res.slopes[s]));
        }
        System.out.println(sb);

        double off = 0;
        double def = 0;
        int offN = 0;
        int defN = 0;
        for (int s = 0; s < n; s++) {
            if (OFFENCE[s]) {
                off += res.slopes[s];
                offN++;
            } else {
                def += res.slopes[s];
                defN++;
            }
        }
        System.out.printf("Average slope: attack group (inside, outside, playmaking, ballSecurity) %.3f | "
                + "rebounding+defence+discipline group %.3f | ratio %.2f%n", off / offN, def / defN,
                (def / defN) / (off / offN));

        System.out.println("\n=== PER-STAT COMMENTARY ===");
        System.out.printf("Average slope over the 8 stats: %.3f pp per point%n%n", avgSlope);
        for (int s : order) {
            double rel = avgSlope == 0 ? 1 : res.slopes[s] / avgSlope;
            String verdict = rel > HIGH_FACTOR ? "HIGH IMPACT" : (rel < LOW_FACTOR ? "LOW IMPACT" : "balanced");
            System.out.printf("[%s] %s (%.2fx the average)%n", STATS[s], verdict, rel);
            System.out.println("  role: " + ROLES[s]);
            System.out.printf("  win%%: %d=%.1f | %d=%.1f | %d=%.1f%n", min, res.win[s][0], baseline, res.win[s][baseIdx], max, res.win[s][last]);
            if (rel > HIGH_FACTOR || rel < LOW_FACTOR) {
                System.out.printf("  - to equalise, scale this stat's weight in MatchEngine by about %.2f (1 / %.2f)%n", 1 / rel, rel);
            }
            if (floor[s] > 0 && upside[s] > 0 && upside[s] < floor[s] * 0.5) {
                System.out.println("  - diminishing returns: the gain above the baseline is under half the loss below it (clamps?)");
            }
            double mid = res.win[s][baseIdx] - res.reference;
            if (Math.abs(mid) > 2 * Math.sqrt(0.25 / games) * 100) {
                System.out.printf("  - at the baseline the mono team wins %.1f%% (reference %.1f%%): check for home/seed bias%n", res.win[s][baseIdx], res.reference);
            }
            System.out.println();
        }

        System.out.println("=== WIN% CURVE ===");
        System.out.printf("%-17s", "Stat");
        for (int t : tiers) {
            System.out.printf(" | %5d", t);
        }
        System.out.println();
        for (int s = 0; s < n; s++) {
            System.out.printf("%-17s", STATS[s]);
            for (int t = 0; t < tiers.size(); t++) {
                System.out.printf(" | %5.1f", res.win[s][t]);
            }
            System.out.println();
        }
        System.out.println("\nDone.");
    }

    // ------------------------------------------------------------------ helpers

    private static List<Integer> tiers(int min, int max, int baseline, int step) {
        TreeSet<Integer> set = new TreeSet<>();
        for (int v = min; v <= max; v += step) {
            set.add(v);
        }
        set.add(max);
        set.add(baseline);
        return new ArrayList<>(set);
    }

    private static int[] baselineArray(int baseline) {
        int[] r = new int[STATS.length];
        java.util.Arrays.fill(r, baseline);
        return r;
    }

    private static TeamRatings team(String name, int[] r) {
        return new TeamRatings(name, r[0], r[1], r[2], r[3], r[4], r[5], r[6], r[7]);
    }

    private static int intArg(String[] args, int i, int fallback) {
        return args.length > i ? Integer.parseInt(args[i]) : fallback;
    }
}
