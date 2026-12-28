package com.basketballsim.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.basketballsim.service.PostseasonPlanner.Format;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class PostseasonPlannerTest {

    @Test
    void smallConferencesSkipThePlayIn() {
        assertEquals(new Format(2, false), PostseasonPlanner.formatFor(3));   // 6-team league
        assertEquals(new Format(4, false), PostseasonPlanner.formatFor(6));   // 12 teams
        assertEquals(new Format(4, false), PostseasonPlanner.formatFor(7));
        assertEquals(new Format(8, false), PostseasonPlanner.formatFor(8));
        assertEquals(new Format(8, false), PostseasonPlanner.formatFor(9));   // 8 spots, but no seeds 9 and 10 yet
    }

    @Test
    void theNbaFormatNeedsAtLeastTenTeamsPerConference() {
        assertEquals(new Format(8, true), PostseasonPlanner.formatFor(10));   // 20 teams
        assertEquals(new Format(8, true), PostseasonPlanner.formatFor(12));   // 24 teams
        assertEquals(new Format(8, true), PostseasonPlanner.formatFor(30));   // 60 teams
    }

    @Test
    void conferenceRoundsAreLogTwoOfTheField() {
        assertEquals(1, new Format(2, false).conferenceRounds());
        assertEquals(2, new Format(4, false).conferenceRounds());
        assertEquals(3, new Format(8, true).conferenceRounds());
    }

    @Test
    void aConferenceNeedsAtLeastTwoTeams() {
        assertThrows(IllegalArgumentException.class, () -> PostseasonPlanner.formatFor(1));
    }

    @Test
    void seedOrderGivesTheNbaBracket() {
        assertEquals(List.of(1, 2), PostseasonPlanner.seedOrder(2));
        assertEquals(List.of(1, 4, 2, 3), PostseasonPlanner.seedOrder(4));
        assertEquals(List.of(1, 8, 4, 5, 2, 7, 3, 6), PostseasonPlanner.seedOrder(8));
    }

    @Test
    void everySeedAppearsOnceAndEachFirstRoundPairSumsToFieldPlusOne() {
        for (int field : new int[] {2, 4, 8, 16}) {
            List<Integer> order = PostseasonPlanner.seedOrder(field);
            assertEquals(field, new HashSet<>(order).size());
            for (int i = 0; i < field; i += 2) {
                assertEquals(field + 1, order.get(i) + order.get(i + 1));
                assertTrue(order.get(i) < order.get(i + 1), "the better seed is listed first");
            }
        }
    }

    @Test
    void theTopSeedsCanOnlyMeetInTheLastRounds() {
        List<Integer> order = PostseasonPlanner.seedOrder(8);
        // slots (1,2) feed one round-2 series and (3,4) the other: seed 1 and seed 2 are on different halves
        assertTrue(order.indexOf(1) / 4 != order.indexOf(2) / 4);
        assertTrue(order.indexOf(1) / 4 == order.indexOf(4) / 4);
    }

    @Test
    void invalidFieldsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> PostseasonPlanner.seedOrder(6));
        assertThrows(IllegalArgumentException.class, () -> PostseasonPlanner.seedOrder(1));
    }

    @Test
    void winnersFeedTheNextRoundByPairsOfSlots() {
        assertEquals(1, PostseasonPlanner.nextSlot(1));
        assertEquals(1, PostseasonPlanner.nextSlot(2));
        assertEquals(2, PostseasonPlanner.nextSlot(3));
        assertEquals(2, PostseasonPlanner.nextSlot(4));
        assertTrue(PostseasonPlanner.feedsSlotA(1));
        assertFalse(PostseasonPlanner.feedsSlotA(2));
        assertTrue(PostseasonPlanner.feedsSlotA(3));
    }
}
