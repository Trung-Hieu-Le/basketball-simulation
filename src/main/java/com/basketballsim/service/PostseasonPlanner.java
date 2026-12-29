package com.basketballsim.service;

import com.basketballsim.domain.Conference;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure rules of the postseason shape (shared by the Playoffs and the NBA Cup knockout). Four conferences, each with
 * n = N / 4 teams. Per conference:
 * <ul>
 *   <li>n &lt; {@link #PLAY_IN_MIN_TEAMS}: the top {@link #SMALL_FIELD} teams reach the playoffs, no Play-In;
 *       bracket 1v4, 2v3, then the conference final;</li>
 *   <li>n &gt;= {@link #PLAY_IN_MIN_TEAMS}: the top {@link #MAX_PLAYOFF_TEAMS} reach the playoffs; seeds 1-6 go
 *       straight in and seeds 7-10 play the Play-In as in the NBA; bracket 1v8, 4v5, 2v7, 3v6, semifinals, final;</li>
 * </ul>
 * Then the four conference champions meet across conferences: EAST v WEST and NORTH v SOUTH (semifinals), the winners
 * play the Finals and the two losers one third-place game.
 */
public final class PostseasonPlanner {

    public static final int SMALL_FIELD = 4;
    public static final int MAX_PLAYOFF_TEAMS = 8;
    /** Teams per conference from which the big format (8 teams + Play-In) is used. */
    public static final int PLAY_IN_MIN_TEAMS = 12;
    public static final int PLAY_IN_FIRST_SEED = 7;
    public static final int PLAY_IN_TEAMS = 4;
    public static final int PLAY_IN_BEST_OF = 1;
    public static final int PLAYOFF_BEST_OF = 3;
    /** The third-place match is always one game, whatever the length of the other series. */
    public static final int THIRD_PLACE_BEST_OF = 1;

    /** Slot of the Finals and of the third-place game in their round. */
    public static final int FINAL_SLOT = 1;
    public static final int THIRD_PLACE_SLOT = 2;

    /** @param playoffTeams seeds that reach the playoffs per conference; @param playIn whether seeds 7-10 play off first */
    public record Format(int playoffTeams, boolean playIn) {

        /** Rounds inside one conference (up to the conference final). */
        public int conferenceRounds() {
            return Integer.numberOfTrailingZeros(playoffTeams);
        }

        /** Round number of the cross-conference semifinals. */
        public int semiRound() {
            return conferenceRounds() + 1;
        }

        /** Round number of the Finals and of the third-place game. */
        public int finalRound() {
            return conferenceRounds() + 2;
        }
    }

    /** How a team of the regular-season table is treated in the postseason (for the highlight and the divider). */
    public enum Tier {
        PLAYOFFS, PLAY_IN, OUT
    }

    private PostseasonPlanner() {
    }

    public static Format formatFor(int teamsPerConference) {
        if (teamsPerConference < SMALL_FIELD) {
            throw new IllegalArgumentException("A conference needs at least " + SMALL_FIELD + " teams, got " + teamsPerConference);
        }
        return teamsPerConference >= PLAY_IN_MIN_TEAMS
                ? new Format(MAX_PLAYOFF_TEAMS, true)
                : new Format(SMALL_FIELD, false);
    }

    /** Tier of the team ranked {@code rank} (1-based) in its conference. */
    public static Tier tierOf(int rank, Format format) {
        if (format.playIn()) {
            if (rank < PLAY_IN_FIRST_SEED) {
                return Tier.PLAYOFFS;
            }
            return rank < PLAY_IN_FIRST_SEED + PLAY_IN_TEAMS ? Tier.PLAY_IN : Tier.OUT;
        }
        return rank <= format.playoffTeams() ? Tier.PLAYOFFS : Tier.OUT;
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

    /** Semifinal a conference champion plays in: EAST and WEST in semifinal 1, NORTH and SOUTH in semifinal 2. */
    public static int semiSlot(Conference conference) {
        return conference.ordinal() / 2 + 1;
    }

    /** EAST and NORTH take position A of their semifinal, WEST and SOUTH position B. */
    public static boolean semiFeedsSlotA(Conference conference) {
        return conference.ordinal() % 2 == 0;
    }
}
