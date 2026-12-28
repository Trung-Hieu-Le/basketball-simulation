package com.basketballsim.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.basketballsim.domain.Conference;
import com.basketballsim.domain.Team;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SeasonServiceTest {

    @Test
    void teamCountIsAMultipleOfTwelveBetween24And84() {
        for (int ok : new int[] {24, 36, 48, 60, 72, 84}) {
            assertTrue(SeasonService.isValidTeamCount(ok), "valid " + ok);
        }
        for (int bad : new int[] {0, 12, 18, 25, 30, 90, 96, -12}) {
            assertFalse(SeasonService.isValidTeamCount(bad), "invalid " + bad);
        }
    }

    @Test
    void theSelectOffersMultiplesOfTwelveUpToTheTeamsThatExist() {
        assertEquals(List.of(), SeasonService.allowedTeamCounts(23));
        assertEquals(List.of(24), SeasonService.allowedTeamCounts(24));
        assertEquals(List.of(24, 36), SeasonService.allowedTeamCounts(47));
        assertEquals(List.of(24, 36, 48, 60, 72, 84), SeasonService.allowedTeamCounts(92)); // never above 84
    }

    @Test
    void teamsPerConferenceIsAQuarter() {
        assertEquals(6, SeasonService.teamsPerConference(24));
        assertEquals(15, SeasonService.teamsPerConference(60));
        assertEquals(21, SeasonService.teamsPerConference(84));
    }

    @Test
    void snakeDealKeepsAllTwelveGroupsTheSameSize() {
        int teams = 60;
        Map<Integer, Integer> perGroup = new HashMap<>();
        for (int rank = 0; rank < teams; rank++) {
            perGroup.merge(SeasonService.snakeGroup(rank), 1, Integer::sum);
        }

        assertEquals(SeasonService.GROUPS, perGroup.size());
        perGroup.values().forEach(size -> assertEquals(teams / SeasonService.GROUPS, size));
    }

    @Test
    void snakeDealReversesEveryOtherRow() {
        assertEquals(0, SeasonService.snakeGroup(0));
        assertEquals(11, SeasonService.snakeGroup(11));
        assertEquals(11, SeasonService.snakeGroup(12));
        assertEquals(0, SeasonService.snakeGroup(23));
        assertEquals(0, SeasonService.snakeGroup(24));
    }

    @Test
    void groupsAreDealtEastWestNorthSouthThreeDivisionsEach() {
        assertEquals(Conference.EAST, SeasonService.conferenceOfGroup(0));
        assertEquals(1, SeasonService.divisionOfGroup(0));
        assertEquals(Conference.EAST, SeasonService.conferenceOfGroup(2));
        assertEquals(3, SeasonService.divisionOfGroup(2));
        assertEquals(Conference.WEST, SeasonService.conferenceOfGroup(3));
        assertEquals(Conference.NORTH, SeasonService.conferenceOfGroup(6));
        assertEquals(Conference.SOUTH, SeasonService.conferenceOfGroup(11));
        assertEquals(3, SeasonService.divisionOfGroup(11));
    }

    @Test
    void dealingFollowsEloNotTheFixedRatings() {
        // 24 teams with identical ratings but ELO 1000 + i: the order is decided by ELO alone
        List<Team> teams = new ArrayList<>();
        for (int i = 0; i < 24; i++) {
            Team t = new Team();
            t.setId((long) i);
            t.setName(String.format("Team %02d", i));
            t.setElo(1000 + i);
            teams.add(t);
        }
        List<Team> ordered = teams.stream().sorted(SeasonService.ELO_ORDER).toList();

        assertEquals(1023, ordered.get(0).getElo());
        assertEquals(1000, ordered.get(23).getElo());
        // best team -> EAST division 1, the 12th best -> SOUTH division 3, the 13th best -> SOUTH division 3 again
        assertEquals(Conference.EAST, SeasonService.conferenceOfGroup(SeasonService.snakeGroup(0)));
        assertEquals(Conference.SOUTH, SeasonService.conferenceOfGroup(SeasonService.snakeGroup(11)));
        assertEquals(Conference.SOUTH, SeasonService.conferenceOfGroup(SeasonService.snakeGroup(12)));
    }

    @Test
    void eloTiesAreBrokenByRatingThenName() {
        Team strong = new Team();
        strong.setName("B");
        strong.setInsideScoring(90);
        Team weak = new Team();
        weak.setName("A");
        Team sameAsWeak = new Team();
        sameAsWeak.setName("C");

        List<Team> ordered = List.of(sameAsWeak, weak, strong).stream().sorted(SeasonService.ELO_ORDER).toList();

        assertEquals("B", ordered.get(0).getName());   // higher overall rating
        assertEquals("A", ordered.get(1).getName());   // equal rating: by name
        assertEquals("C", ordered.get(2).getName());
    }
}
