package com.basketballsim.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The regular season is a single round robin inside each of the 4 conferences: n = N / 4 teams per conference,
 * n - 1 games per team, 4 * n * (n - 1) / 2 games in total.
 */
class ConferenceScheduleTest {

    private record Expected(int teams, int gamesPerTeam, int totalGames) {
    }

    private static final List<Expected> TABLE = List.of(
            new Expected(24, 5, 60),
            new Expected(36, 8, 144),
            new Expected(48, 11, 264),
            new Expected(60, 14, 420),
            new Expected(72, 17, 612),
            new Expected(84, 20, 840));

    @Test
    void gameCountsMatchTheDocumentedTable() {
        for (Expected e : TABLE) {
            int n = SeasonService.teamsPerConference(e.teams());
            int perConference = ScheduleGenerator.singleRoundRobin(n).size();

            assertEquals(e.totalGames(), SeasonService.CONFERENCES * perConference, e.teams() + " teams, total");
            assertEquals(e.gamesPerTeam(), n - 1, e.teams() + " teams, per team");
            assertEquals(n * (n - 1) / 2, perConference);
        }
    }

    @Test
    void everyTeamPlaysExactlyNMinusOneGames() {
        for (Expected e : TABLE) {
            int n = SeasonService.teamsPerConference(e.teams());
            Map<Integer, Integer> games = new HashMap<>();
            for (ScheduleGenerator.Pairing p : ScheduleGenerator.singleRoundRobin(n)) {
                games.merge(p.home(), 1, Integer::sum);
                games.merge(p.away(), 1, Integer::sum);
            }
            assertEquals(n, games.size());
            games.values().forEach(g -> assertEquals(e.gamesPerTeam(), g));
        }
    }

    @Test
    void homeGamesDifferByAtMostOne() {
        for (Expected e : TABLE) {
            int n = SeasonService.teamsPerConference(e.teams());
            Map<Integer, Integer> home = new HashMap<>();
            for (ScheduleGenerator.Pairing p : ScheduleGenerator.singleRoundRobin(n)) {
                home.merge(p.home(), 1, Integer::sum);
            }
            int min = home.values().stream().mapToInt(Integer::intValue).min().orElse(0);
            int max = home.values().stream().mapToInt(Integer::intValue).max().orElse(0);
            assertTrue(max - min <= 1, "home games spread " + min + ".." + max + " for n=" + n);
        }
    }

    @Test
    void roundCountIsNMinusOneForEvenAndNForOddConferences() {
        assertEquals(5, ScheduleGenerator.singleRoundRobin(6).stream().mapToInt(ScheduleGenerator.Pairing::round).max().orElse(0));
        assertEquals(15, ScheduleGenerator.singleRoundRobin(15).stream().mapToInt(ScheduleGenerator.Pairing::round).max().orElse(0));
    }
}
