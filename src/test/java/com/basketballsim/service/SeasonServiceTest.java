package com.basketballsim.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SeasonServiceTest {

    @Test
    void teamCountMustBeAMultipleOfSix() {
        assertTrue(SeasonService.isValidTeamCount(6));
        assertTrue(SeasonService.isValidTeamCount(12));
        assertTrue(SeasonService.isValidTeamCount(60));
        assertFalse(SeasonService.isValidTeamCount(0));
        assertFalse(SeasonService.isValidTeamCount(5));
        assertFalse(SeasonService.isValidTeamCount(13));
        assertFalse(SeasonService.isValidTeamCount(-6));
    }

    @Test
    void theSelectOffersMultiplesOfSixUpToTheTeamsThatExist() {
        assertEquals(java.util.List.of(), SeasonService.allowedTeamCounts(5));
        assertEquals(java.util.List.of(6), SeasonService.allowedTeamCounts(6));
        assertEquals(java.util.List.of(6, 12), SeasonService.allowedTeamCounts(17));
        assertEquals(10, SeasonService.allowedTeamCounts(60).size());
        assertEquals(60, SeasonService.allowedTeamCounts(60).get(9));
    }

    @Test
    void snakeDealKeepsAllSixGroupsTheSameSize() {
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
        assertEquals(5, SeasonService.snakeGroup(5));
        assertEquals(5, SeasonService.snakeGroup(6));
        assertEquals(0, SeasonService.snakeGroup(11));
        assertEquals(0, SeasonService.snakeGroup(12));
    }
}
