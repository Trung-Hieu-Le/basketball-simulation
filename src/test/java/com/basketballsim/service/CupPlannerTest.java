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
        assertFalse(CupPlanner.isAvailable(6));
        assertTrue(CupPlanner.isAvailable(12));
        assertTrue(CupPlanner.isAvailable(60));
    }

    /**
     * 12 teams: East divisions 1-3 own teams 1-2, 3-4, 5-6; West divisions own 7-8, 9-10, 11-12.
     * Ranking (best first): 1 3 5 7 9 11 are the group winners (each ahead of its division mate), then the rest.
     */
    private static List<Row> twelveTeamRanking() {
        List<Row> rows = new ArrayList<>();
        rows.add(row(5, Conference.EAST, 3));   // best record overall
        rows.add(row(1, Conference.EAST, 1));
        rows.add(row(9, Conference.WEST, 2));
        rows.add(row(2, Conference.EAST, 1));   // not a winner: 1 is ahead of it in its group
        rows.add(row(3, Conference.EAST, 2));
        rows.add(row(7, Conference.WEST, 1));
        rows.add(row(4, Conference.EAST, 2));
        rows.add(row(11, Conference.WEST, 3));
        rows.add(row(10, Conference.WEST, 2));
        rows.add(row(6, Conference.EAST, 3));
        rows.add(row(8, Conference.WEST, 1));
        rows.add(row(12, Conference.WEST, 3));
        return rows;
    }

    @Test
    void everyGroupWinnerQualifiesPlusTheBestNonWinnerOfEachConference() {
        Map<Conference, List<Long>> q = CupPlanner.qualifiers(twelveTeamRanking());

        // East winners 5, 1, 3 (in ranking order) + wild card 2 (best non-winner east)
        assertEquals(List.of(5L, 1L, 2L, 3L), q.get(Conference.EAST));
        // West winners 9, 7, 11 + wild card 10 (best non-winner west)
        assertEquals(List.of(9L, 7L, 11L, 10L), q.get(Conference.WEST));
    }

    @Test
    void eachConferenceSendsFourTeamsSeededByCupRecord() {
        Map<Conference, List<Long>> q = CupPlanner.qualifiers(twelveTeamRanking());

        assertEquals(CupPlanner.KNOCKOUT_TEAMS_PER_CONFERENCE, q.get(Conference.EAST).size());
        assertEquals(CupPlanner.KNOCKOUT_TEAMS_PER_CONFERENCE, q.get(Conference.WEST).size());
    }

    @Test
    void aWildCardCanOutrankAGroupWinnerInTheSeeding() {
        List<Row> rows = new ArrayList<>();
        rows.add(row(1, Conference.EAST, 1));
        rows.add(row(2, Conference.EAST, 1));  // wild card, ranked 2nd east
        rows.add(row(3, Conference.EAST, 2));  // winner of division 2
        rows.add(row(4, Conference.EAST, 3));  // winner of division 3
        rows.add(row(5, Conference.WEST, 1));
        rows.add(row(6, Conference.WEST, 2));
        rows.add(row(7, Conference.WEST, 3));
        rows.add(row(8, Conference.WEST, 1));  // west wild card, last

        Map<Conference, List<Long>> q = CupPlanner.qualifiers(rows);

        assertEquals(List.of(1L, 2L, 3L, 4L), q.get(Conference.EAST));
        assertEquals(List.of(5L, 6L, 7L, 8L), q.get(Conference.WEST));
    }
}
