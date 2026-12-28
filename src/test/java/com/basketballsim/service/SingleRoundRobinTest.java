package com.basketballsim.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SingleRoundRobinTest {

    private static final int[] SIZES = {2, 3, 4, 5, 6, 9, 10};

    @Test
    void everyPairMeetsExactlyOnce() {
        for (int n : SIZES) {
            List<ScheduleGenerator.Pairing> all = ScheduleGenerator.singleRoundRobin(n);

            assertEquals(n * (n - 1) / 2, all.size(), "games for n=" + n);
            Set<String> pairs = new HashSet<>();
            for (ScheduleGenerator.Pairing p : all) {
                assertTrue(p.home() != p.away());
                assertTrue(p.home() >= 0 && p.home() < n && p.away() >= 0 && p.away() < n);
                assertTrue(pairs.add(Math.min(p.home(), p.away()) + "-" + Math.max(p.home(), p.away())),
                        "pair twice " + p + " for n=" + n);
            }
        }
    }

    @Test
    void aTeamPlaysAtMostOncePerRoundAndRestsOnlyWhenTheSizeIsOdd() {
        for (int n : SIZES) {
            Map<Integer, Set<Integer>> teamsByRound = new HashMap<>();
            for (ScheduleGenerator.Pairing p : ScheduleGenerator.singleRoundRobin(n)) {
                Set<Integer> seen = teamsByRound.computeIfAbsent(p.round(), r -> new HashSet<>());
                assertTrue(seen.add(p.home()), "team twice in round " + p.round() + ", n=" + n);
                assertTrue(seen.add(p.away()), "team twice in round " + p.round() + ", n=" + n);
            }
            int rounds = n % 2 == 0 ? n - 1 : n;
            assertEquals(rounds, teamsByRound.size(), "rounds for n=" + n);
            for (Set<Integer> teams : teamsByRound.values()) {
                assertEquals(n % 2 == 0 ? n : n - 1, teams.size(), "teams playing in a round, n=" + n);
            }
        }
    }

    @Test
    void homeGamesDifferByAtMostOne() {
        for (int n : SIZES) {
            Map<Integer, Integer> homes = new HashMap<>();
            for (ScheduleGenerator.Pairing p : ScheduleGenerator.singleRoundRobin(n)) {
                homes.merge(p.home(), 1, Integer::sum);
            }
            int min = Integer.MAX_VALUE;
            int max = 0;
            for (int team = 0; team < n; team++) {
                int h = homes.getOrDefault(team, 0);
                min = Math.min(min, h);
                max = Math.max(max, h);
            }
            assertTrue(max - min <= 1, "home games range " + min + ".." + max + " for n=" + n);
        }
    }

    @Test
    void homeForAnswersTrueForExactlyOneSideOfEveryPair() {
        for (int n : SIZES) {
            for (int a = 0; a < n; a++) {
                for (int b = a + 1; b < n; b++) {
                    assertTrue(ScheduleGenerator.homeFor(a, b, n) != ScheduleGenerator.homeFor(b, a, n),
                            "pair " + a + "," + b + " n=" + n);
                }
            }
        }
    }

    @Test
    void tooSmallAGroupIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> ScheduleGenerator.singleRoundRobin(1));
    }
}
