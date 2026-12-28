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

class ScheduleGeneratorTest {

    private static final int[] TEAM_COUNTS = {6, 12, 60};

    @Test
    void everyOrderedPairMeetsExactlyOnceSoEveryPairPlaysTwice() {
        for (int n : TEAM_COUNTS) {
            List<ScheduleGenerator.Pairing> all = ScheduleGenerator.doubleRoundRobin(n);

            assertEquals(n * (n - 1), all.size(), "games for n=" + n);
            Set<String> ordered = new HashSet<>();
            for (ScheduleGenerator.Pairing p : all) {
                assertTrue(p.home() != p.away());
                assertTrue(ordered.add(p.home() + ">" + p.away()), "duplicate " + p + " for n=" + n);
            }
            assertEquals(n * (n - 1), ordered.size());
        }
    }

    @Test
    void roundsAreNumberedAndEachTeamPlaysOncePerRound() {
        for (int n : TEAM_COUNTS) {
            Map<Integer, Set<Integer>> teamsByRound = new HashMap<>();
            Map<Integer, Integer> gamesByRound = new HashMap<>();
            for (ScheduleGenerator.Pairing p : ScheduleGenerator.doubleRoundRobin(n)) {
                Set<Integer> seen = teamsByRound.computeIfAbsent(p.round(), r -> new HashSet<>());
                assertTrue(seen.add(p.home()), "team " + p.home() + " twice in round " + p.round() + ", n=" + n);
                assertTrue(seen.add(p.away()), "team " + p.away() + " twice in round " + p.round() + ", n=" + n);
                gamesByRound.merge(p.round(), 1, Integer::sum);
            }
            assertEquals(2 * (n - 1), teamsByRound.size());
            for (int round = 1; round <= 2 * (n - 1); round++) {
                assertEquals(n / 2, gamesByRound.get(round), "games in round " + round + ", n=" + n);
            }
        }
    }

    @Test
    void secondLegRepeatsTheFirstWithHomeAndAwaySwapped() {
        for (int n : TEAM_COUNTS) {
            List<ScheduleGenerator.Pairing> all = ScheduleGenerator.doubleRoundRobin(n);
            int half = all.size() / 2;
            for (int i = 0; i < half; i++) {
                ScheduleGenerator.Pairing first = all.get(i);
                ScheduleGenerator.Pairing second = all.get(half + i);
                assertEquals(first.home(), second.away());
                assertEquals(first.away(), second.home());
                assertEquals(first.round() + n - 1, second.round());
            }
        }
    }

    @Test
    void homeGamesPerTeamDifferByAtMostOneInEachLeg() {
        for (int n : TEAM_COUNTS) {
            Map<Integer, Integer> firstLegHome = new HashMap<>();
            Map<Integer, Integer> secondLegHome = new HashMap<>();
            for (ScheduleGenerator.Pairing p : ScheduleGenerator.doubleRoundRobin(n)) {
                (p.round() <= n - 1 ? firstLegHome : secondLegHome).merge(p.home(), 1, Integer::sum);
            }
            for (Map<Integer, Integer> leg : List.of(firstLegHome, secondLegHome)) {
                int min = Integer.MAX_VALUE;
                int max = 0;
                for (int team = 0; team < n; team++) {
                    int homes = leg.getOrDefault(team, 0);
                    min = Math.min(min, homes);
                    max = Math.max(max, homes);
                }
                assertTrue(max - min <= 1, "home games per leg range " + min + ".." + max + " for n=" + n);
            }
        }
    }

    @Test
    void anOddOrTooSmallTeamCountIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> ScheduleGenerator.doubleRoundRobin(5));
        assertThrows(IllegalArgumentException.class, () -> ScheduleGenerator.doubleRoundRobin(0));
    }
}
