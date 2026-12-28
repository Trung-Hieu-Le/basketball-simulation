package com.basketballsim.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.basketballsim.domain.Conference;
import com.basketballsim.service.StandingsCalculator.Row;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CupPlannerTest {

    /** A ranked row; only the order of the rows matters to the planner. */
    private static Row row(long id, Conference conference, int division) {
        return new Row(id, "T" + id, conference, division, 0, 0, 0, 0);
    }

    @Test
    void theCupNeedsTwoTeamsPerDivision() {
        assertFalse(CupPlanner.isAvailable(12));
        assertTrue(CupPlanner.isAvailable(24));
        assertTrue(CupPlanner.isAvailable(84));
    }

    /**
     * 24 teams: every conference has 3 divisions of 2 teams. Team id = conference * 100 + division * 10 + (1|2), where
     * the "1" team is ahead of its division mate. The ranking lists, best first, the "1" teams of divisions in the
     * order given by {@code winnerOrder} and then the "2" teams in the same order.
     */
    private static List<Row> ranking() {
        List<Row> rows = new ArrayList<>();
        int[][] order = {{3, 1}, {1, 1}, {2, 1}}; // the division order inside a conference, by record
        for (int mate = 1; mate <= 2; mate++) {
            for (Conference c : Conference.values()) {
                for (int[] d : order) {
                    rows.add(row(c.ordinal() * 100L + d[0] * 10L + mate, c, d[0]));
                }
            }
        }
        return rows;
    }

    @Test
    void everyGroupWinnerQualifiesPlusTheBestNonWinnerOfEachConference() {
        Map<Conference, List<Long>> q = CupPlanner.qualifiers(ranking());

        // EAST winners: division 3, 1, 2 in ranking order, wild card = best runner-up = division 3's "2" team
        assertEquals(List.of(31L, 11L, 21L, 32L), q.get(Conference.EAST));
        assertEquals(List.of(131L, 111L, 121L, 132L), q.get(Conference.WEST));
    }

    @Test
    void eachOfTheFourConferencesSendsExactlyFourTeams() {
        Map<Conference, List<Long>> q = CupPlanner.qualifiers(ranking());

        assertEquals(4, q.size());
        for (Conference c : Conference.values()) {
            assertEquals(CupPlanner.KNOCKOUT_TEAMS_PER_CONFERENCE, q.get(c).size(), c.name());
        }
    }

    @Test
    void qualifyReportsGroupWinnersAndOneWildCardPerConference() {
        CupPlanner.Qualified q = CupPlanner.qualify(ranking());

        assertEquals(12, q.groupWinners().size());
        assertEquals(4, q.wildCards().size());
        assertTrue(q.groupWinners().containsAll(List.of(31L, 11L, 21L)));
        assertTrue(q.wildCards().contains(32L));
        assertFalse(q.groupWinners().contains(32L));
    }

    @Test
    void aWildCardCanOutrankAGroupWinnerInTheSeeding() {
        List<Row> rows = new ArrayList<>();
        // EAST: division 1's runner-up (id 2) is better than the winners of divisions 2 and 3
        rows.add(row(1, Conference.EAST, 1));
        rows.add(row(2, Conference.EAST, 1));
        rows.add(row(3, Conference.EAST, 2));
        rows.add(row(4, Conference.EAST, 3));
        for (Conference c : List.of(Conference.WEST, Conference.NORTH, Conference.SOUTH)) {
            long base = 100L * c.ordinal();
            rows.add(row(base + 1, c, 1));
            rows.add(row(base + 2, c, 2));
            rows.add(row(base + 3, c, 3));
            rows.add(row(base + 4, c, 1));
        }

        Map<Conference, List<Long>> q = CupPlanner.qualifiers(rows);

        assertEquals(List.of(1L, 2L, 3L, 4L), q.get(Conference.EAST));
        assertEquals(List.of(101L, 102L, 103L, 104L), q.get(Conference.WEST));
    }
}
