package com.basketballsim.service;

import java.util.ArrayList;
import java.util.List;

/**
 * Double round-robin: every pair meets twice, once at each team's court. N teams (N even) give 2 x (N - 1) rounds
 * of N / 2 games; rounds 1..N-1 are the first leg, N..2N-2 the same pairings with home and away swapped.
 *
 * <p>Pairings come from the circle method (every team plays exactly once per round). Home court is decided per pair
 * from the circular distance between the two team indexes, which gives each team N/2 - 1 or N/2 home games in a
 * leg (difference at most 1) whatever the round order is. Runs of consecutive home games are not controlled.
 */
public final class ScheduleGenerator {

    /** Team indexes are positions in the list the caller supplies (0..N-1). */
    public record Pairing(int round, int home, int away) {
    }

    private ScheduleGenerator() {
    }

    public static List<Pairing> doubleRoundRobin(int teams) {
        if (teams < 2 || teams % 2 != 0) {
            throw new IllegalArgumentException("A round-robin needs an even number of teams (at least 2), got " + teams);
        }
        int[] circle = new int[teams];
        for (int i = 0; i < teams; i++) {
            circle[i] = i;
        }

        List<Pairing> firstLeg = new ArrayList<>();
        for (int round = 1; round < teams; round++) {
            for (int k = 0; k < teams / 2; k++) {
                int a = circle[k];
                int b = circle[teams - 1 - k];
                boolean aHome = firstIsHome(a, b, teams);
                firstLeg.add(new Pairing(round, aHome ? a : b, aHome ? b : a));
            }
            // keep circle[0] fixed, rotate the rest by one place
            int last = circle[teams - 1];
            System.arraycopy(circle, 1, circle, 2, teams - 2);
            circle[1] = last;
        }

        List<Pairing> all = new ArrayList<>(firstLeg);
        for (Pairing p : firstLeg) {
            all.add(new Pairing(p.round() + teams - 1, p.away(), p.home()));
        }
        return all;
    }

    /**
     * Single round-robin for any group size (even or odd): every pair meets once. For an odd size one team rests
     * each round (a dummy team is added and its games dropped). Home court per pair comes from {@link #homeFor},
     * which keeps each team's home games within 1 of the others'. Rounds are numbered from 1.
     */
    public static List<Pairing> singleRoundRobin(int teams) {
        if (teams < 2) {
            throw new IllegalArgumentException("A round-robin needs at least 2 teams, got " + teams);
        }
        int size = teams % 2 == 0 ? teams : teams + 1; // the extra index `teams` is the dummy (bye)
        int[] circle = new int[size];
        for (int i = 0; i < size; i++) {
            circle[i] = i;
        }
        List<Pairing> pairings = new ArrayList<>();
        for (int round = 1; round < size; round++) {
            for (int k = 0; k < size / 2; k++) {
                int a = circle[k];
                int b = circle[size - 1 - k];
                if (a < teams && b < teams) {
                    boolean aHome = homeFor(a, b, teams);
                    pairings.add(new Pairing(round, aHome ? a : b, aHome ? b : a));
                }
            }
            int last = circle[size - 1];
            System.arraycopy(circle, 1, circle, 2, size - 2);
            circle[1] = last;
        }
        return pairings;
    }

    /** Home court for the pair (a, b) among {@code teams} teams, any parity; exactly one of (a,b), (b,a) is true. */
    static boolean homeFor(int a, int b, int teams) {
        if (teams % 2 == 0) {
            return firstIsHome(a, b, teams);
        }
        // odd size: a hosts the next (teams - 1) / 2 teams clockwise, so every team hosts exactly that many
        return Math.floorMod(b - a, teams) <= (teams - 1) / 2;
    }

    /** Is team a at home against team b? Exactly one of (a,b) and (b,a) answers true. */
    static boolean firstIsHome(int a, int b, int teams) {
        int distance = Math.floorMod(b - a, teams); // 1..teams-1, clockwise from a to b
        int half = teams / 2;
        if (distance < half) {
            return true;
        }
        if (distance > half) {
            return false;
        }
        return a < b; // the opposite team: the lower index plays at home
    }
}
