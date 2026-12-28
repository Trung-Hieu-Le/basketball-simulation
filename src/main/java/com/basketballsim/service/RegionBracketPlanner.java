package com.basketballsim.service;

import com.basketballsim.domain.SeriesStage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure bracket math of a REGION season (double elimination), no database. Port of football's region bracket.
 *
 * <p>With a bracket of K = 2^n teams: the Winner bracket has n-1 rounds (W1..), then the Winner Final; the losers
 * of W1..W{n-2} drop into the Lower bracket, compact rounds halve the survivors when needed, the losers of the last
 * Winner round enter the Lower semis, a 4th-place match feeds the Lower Final, and the Lower Final winner meets the
 * Winner Final winner in the Grand Final (a single game, no reset). When the field is not a power of two the
 * lowest seeds first play a Play-In (best against worst) for the last seats of the bracket.
 *
 * <p>Every game is a single game (best of 1). A slot is identified by {@code stage:round:slot} (all 0-based); see
 * {@link #key}.
 */
public final class RegionBracketPlanner {

    public static final int MIN_TEAMS = 4;
    public static final int MAX_TEAMS = 32;
    public static final int BEST_OF = 1;

    private RegionBracketPlanner() {
    }

    /** One game of the bracket. {@code label} is what the page shows on the card and in the column header. */
    public record Slot(SeriesStage stage, int round, int slot, String label) {

        public String key() {
            return RegionBracketPlanner.key(stage, round, slot);
        }
    }

    /** Where a team goes: the slot with key {@code to}, as team A (true) or team B (false). */
    public record Feed(String to, boolean teamA) {
    }

    /**
     * @param bracketSize  K, the size of the Winner bracket (power of two)
     * @param directSpots  seeds 1..directSpots go straight to the bracket; 0 for a power-of-two field
     * @param playInPairs  1-based seed pairs {high, low} of the Play-In games, in slot order
     * @param winnerFeeds  slot key -> where the winner goes
     * @param loserFeeds   slot key -> where the loser goes (empty list = eliminated or ranked)
     */
    public record Plan(int teamCount, int bracketSize, int directSpots, List<int[]> playInPairs, List<Slot> slots,
                       Map<String, List<Feed>> winnerFeeds, Map<String, List<Feed>> loserFeeds) {

        public boolean hasPlayIn() {
            return !playInPairs.isEmpty();
        }
    }

    public static String key(SeriesStage stage, int round, int slot) {
        return stage.name() + ":" + round + ":" + slot;
    }

    public static boolean isPowerOfTwo(int n) {
        return n > 0 && (n & (n - 1)) == 0;
    }

    /** Smallest power of two that holds {@code teamCount} teams. */
    public static int pad(int teamCount) {
        int pad = 1;
        while (pad < teamCount) {
            pad *= 2;
        }
        return pad;
    }

    public static Plan plan(int teamCount) {
        if (teamCount < MIN_TEAMS || teamCount > MAX_TEAMS) {
            throw new IllegalArgumentException("A region season needs " + MIN_TEAMS + " to " + MAX_TEAMS + " teams.");
        }
        int pad = pad(teamCount);
        int direct = Math.max(0, pad - teamCount);
        int k = isPowerOfTwo(teamCount) ? teamCount : pad / 2;
        List<int[]> pairs = playInPairs(teamCount, direct);

        List<Slot> slots = new ArrayList<>();
        for (int i = 0; i < pairs.size(); i++) {
            slots.add(new Slot(SeriesStage.PLAYIN, 0, i, "Play-In"));
        }
        slots.addAll(buildSlots(k));
        Map<String, List<Feed>> winnerFeeds = new LinkedHashMap<>();
        Map<String, List<Feed>> loserFeeds = new LinkedHashMap<>();
        buildFeeds(k, winnerFeeds, loserFeeds);
        return new Plan(teamCount, k, direct, pairs, slots, winnerFeeds, loserFeeds);
    }

    /** Seeds 1..direct go straight in; the others play each other best against worst. */
    static List<int[]> playInPairs(int teamCount, int direct) {
        List<int[]> pairs = new ArrayList<>();
        if (direct == 0) {
            return pairs;
        }
        int playInCount = (teamCount - direct) / 2;
        for (int i = 1; i <= playInCount; i++) {
            pairs.add(new int[] {direct + i, teamCount - i + 1});
        }
        return pairs;
    }

    /**
     * First Winner round pairings of bracket seeds, ordered left half then right half (1 v K, 2 v K-1 ...): slot i of
     * W1 plays {@code pairings.get(i)}.
     */
    public static List<int[]> winnerFirstRoundPairings(int k) {
        int half = k / 2;
        List<int[]> left = new ArrayList<>();
        List<int[]> right = new ArrayList<>();
        for (int i = 0; i < half; i++) {
            int[] pair = {i + 1, k - i};
            (i % 2 == 0 ? left : right).add(pair);
        }
        left.addAll(right);
        return left;
    }

    // ------------------------------------------------------------ topology

    static int log2(int k) {
        return Integer.numberOfTrailingZeros(k);
    }

    /** Winner rounds before the Winner Final. */
    static int winnerWingRounds(int k) {
        return Math.max(1, log2(k) - 1);
    }

    /** One step of the Lower bracket before the Lower semis: a "drop" (losers of a Winner round join) or a "compact". */
    record LowerStep(boolean drop, int wbRound, int matchCount) {
    }

    static List<LowerStep> lowerPlan(int k) {
        int wing = winnerWingRounds(k);
        List<LowerStep> plan = new ArrayList<>();
        if (wing <= 1) {
            return plan;
        }
        plan.add(new LowerStep(true, 0, k / 4));
        int survivors = k / 4;
        for (int wb = 1; wb <= wing - 2; wb++) {
            int wbLosers = k / (1 << (wb + 1));
            while (survivors > wbLosers) {
                plan.add(new LowerStep(false, -1, survivors / 2));
                survivors /= 2;
            }
            plan.add(new LowerStep(true, wb, wbLosers));
            survivors = wbLosers;
        }
        while (survivors > 2) {
            plan.add(new LowerStep(false, -1, survivors / 2));
            survivors /= 2;
        }
        return plan;
    }

    /** Losers of even Winner rounds (W2, W4 ...) cross to the other half of the Lower bracket (0-based round index odd). */
    static boolean crossesBranch(int round) {
        return round % 2 == 1;
    }

    static int mirrorSlot(int slot, int matchCount) {
        return (slot + matchCount / 2) % matchCount;
    }

    static List<Slot> buildSlots(int k) {
        List<Slot> slots = new ArrayList<>();
        int wing = winnerWingRounds(k);
        for (int round = 0; round < wing; round++) {
            int matchCount = k >> (round + 1);
            for (int slot = 0; slot < matchCount; slot++) {
                slots.add(new Slot(SeriesStage.WINNER, round, slot, "Winner R" + (round + 1)));
            }
        }
        slots.add(new Slot(SeriesStage.WINNER, wing, 0, "Winner Final"));

        List<LowerStep> plan = lowerPlan(k);
        for (int i = 0; i < plan.size(); i++) {
            for (int slot = 0; slot < plan.get(i).matchCount(); slot++) {
                slots.add(new Slot(SeriesStage.LOWER, i + 1, slot, "Lower R" + (i + 1)));
            }
        }
        int next = plan.size() + 1;
        if (wing > 1) {
            for (int slot = 0; slot < 2; slot++) {
                slots.add(new Slot(SeriesStage.LOWER, next, slot, "Lower Semifinal"));
            }
            next++;
        }
        slots.add(new Slot(SeriesStage.FOURTH, next, 0, "4th-place match"));
        next++;
        slots.add(new Slot(SeriesStage.LFINAL, next, 0, "Lower Final (3rd)"));
        slots.add(new Slot(SeriesStage.GRAND, 0, 0, "Grand Final"));
        return slots;
    }

    private static void feed(Map<String, List<Feed>> map, String from, String to, boolean teamA) {
        map.computeIfAbsent(from, x -> new ArrayList<>()).add(new Feed(to, teamA));
    }

    static void buildFeeds(int k, Map<String, List<Feed>> win, Map<String, List<Feed>> lose) {
        int wing = winnerWingRounds(k);
        int wfRound = wing;
        List<LowerStep> plan = lowerPlan(k);
        int steps = plan.size();
        boolean hasPodium = wing > 1;
        int podiumRound = steps + 1;
        int fourthRound = hasPodium ? steps + 2 : 1;
        int lfRound = fourthRound + 1;

        Map<Integer, Integer> dropRoundByWb = new LinkedHashMap<>();
        for (int i = 0; i < steps; i++) {
            if (plan.get(i).drop()) {
                dropRoundByWb.put(plan.get(i).wbRound(), i + 1);
            }
        }
        String fourthKey = key(SeriesStage.FOURTH, fourthRound, 0);
        String lfKey = key(SeriesStage.LFINAL, lfRound, 0);
        String grandKey = key(SeriesStage.GRAND, 0, 0);

        for (int round = 0; round < wing; round++) {
            int matchCount = k >> (round + 1);
            for (int slot = 0; slot < matchCount; slot++) {
                String from = key(SeriesStage.WINNER, round, slot);
                if (round < wing - 1) {
                    feed(win, from, key(SeriesStage.WINNER, round + 1, slot / 2), slot % 2 == 0);
                } else {
                    feed(win, from, key(SeriesStage.WINNER, wfRound, 0), slot == 0);
                }

                if (round == 0 && wing == 1) {
                    feed(lose, from, fourthKey, slot == 0); // K = 4: both losers play the 4th-place match
                } else if (round == wing - 1 && hasPodium) {
                    int target = crossesBranch(round) ? mirrorSlot(slot, matchCount) : slot;
                    feed(lose, from, key(SeriesStage.LOWER, podiumRound, target), false);
                } else if (dropRoundByWb.containsKey(round)) {
                    int lowerRound = dropRoundByWb.get(round);
                    if (round == 0) {
                        int half = matchCount / 2;
                        int lowerSlot;
                        boolean teamA;
                        if (slot < half) {
                            lowerSlot = slot / 2;
                            teamA = slot % 2 == 0;
                        } else {
                            lowerSlot = half / 2 + (slot - half) / 2;
                            teamA = (slot - half) % 2 == 0;
                        }
                        feed(lose, from, key(SeriesStage.LOWER, lowerRound, lowerSlot), teamA);
                    } else {
                        int lowerSlot = crossesBranch(round) ? mirrorSlot(slot, matchCount) : slot;
                        feed(lose, from, key(SeriesStage.LOWER, lowerRound, lowerSlot), false);
                    }
                }
            }
        }

        String wfKey = key(SeriesStage.WINNER, wfRound, 0);
        feed(win, wfKey, grandKey, true);
        feed(lose, wfKey, lfKey, false);

        for (int i = 0; i < steps; i++) {
            int roundIndex = i + 1;
            boolean last = i == steps - 1;
            for (int slot = 0; slot < plan.get(i).matchCount(); slot++) {
                String from = key(SeriesStage.LOWER, roundIndex, slot);
                if (!last) {
                    LowerStep next = plan.get(i + 1);
                    if (next.drop() && next.matchCount() == plan.get(i).matchCount()) {
                        feed(win, from, key(SeriesStage.LOWER, roundIndex + 1, slot), true); // survivors stay in place as A
                    } else {
                        feed(win, from, key(SeriesStage.LOWER, roundIndex + 1, slot / 2), slot % 2 == 0);
                    }
                } else if (hasPodium) {
                    feed(win, from, key(SeriesStage.LOWER, podiumRound, slot), true);
                }
            }
        }
        if (hasPodium) {
            for (int slot = 0; slot < 2; slot++) {
                feed(win, key(SeriesStage.LOWER, podiumRound, slot), fourthKey, slot == 0);
            }
        }
        feed(win, fourthKey, lfKey, true);
        feed(win, lfKey, grandKey, false);
    }
}
