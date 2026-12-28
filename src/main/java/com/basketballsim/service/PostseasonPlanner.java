package com.basketballsim.service;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure rules of the postseason shape. Per conference of C teams:
 * <ul>
 *   <li>the playoff field is P = min({@link #MAX_PLAYOFF_TEAMS}, largest power of two <= C) seeds;</li>
 *   <li>the Play-In (seeds 7-10 as in the NBA) is used only when P = 8 and C >= 10, otherwise the top P go
 *       straight to the playoffs;</li>
 *   <li>the bracket is fixed (no re-seeding): 1v8, 4v5, 2v7, 3v6 for P = 8; the two conference champions meet in
 *       the Finals.</li>
 * </ul>
 */
public final class PostseasonPlanner {

    public static final int MAX_PLAYOFF_TEAMS = 8;
    public static final int PLAY_IN_FIRST_SEED = 7;
    public static final int PLAY_IN_TEAMS = 4;
    public static final int PLAY_IN_BEST_OF = 1;
    public static final int PLAYOFF_BEST_OF = 7;

    /** @param playoffTeams seeds that reach the playoffs per conference; @param playIn whether seeds 7-10 play off first */
    public record Format(int playoffTeams, boolean playIn) {

        /** Rounds inside one conference (the Finals is one more, played across conferences). */
        public int conferenceRounds() {
            return Integer.numberOfTrailingZeros(playoffTeams);
        }
    }

    private PostseasonPlanner() {
    }

    public static Format formatFor(int teamsPerConference) {
        if (teamsPerConference < 2) {
            throw new IllegalArgumentException("A conference needs at least 2 teams, got " + teamsPerConference);
        }
        int playoffTeams = Math.min(MAX_PLAYOFF_TEAMS, Integer.highestOneBit(teamsPerConference));
        boolean playIn = playoffTeams == MAX_PLAYOFF_TEAMS
                && teamsPerConference >= PLAY_IN_FIRST_SEED + PLAY_IN_TEAMS - 1;
        return new Format(playoffTeams, playIn);
    }

    /**
     * Seeds in bracket order, adjacent entries form a first-round series: for 8 it is 1,8,4,5,2,7,3,6, so slot 1 is
     * 1v8, slot 2 is 4v5, slot 3 is 2v7, slot 4 is 3v6, and winners of slots (1,2) and (3,4) meet next.
     */
    public static List<Integer> seedOrder(int playoffTeams) {
        if (playoffTeams < 2 || Integer.bitCount(playoffTeams) != 1) {
            throw new IllegalArgumentException("Playoff field must be a power of two (at least 2), got " + playoffTeams);
        }
        List<Integer> order = new ArrayList<>(List.of(1, 2));
        for (int size = 2; size < playoffTeams; size *= 2) {
            List<Integer> next = new ArrayList<>();
            for (int seed : order) {
                next.add(seed);
                next.add(size * 2 + 1 - seed);
            }
            order = next;
        }
        return order;
    }

    /** Slot (1-based) of the next-round series that the winner of {@code slot} feeds. */
    public static int nextSlot(int slot) {
        return (slot + 1) / 2;
    }

    /** Odd slots feed position A of the next series, even slots position B. */
    public static boolean feedsSlotA(int slot) {
        return slot % 2 == 1;
    }
}
