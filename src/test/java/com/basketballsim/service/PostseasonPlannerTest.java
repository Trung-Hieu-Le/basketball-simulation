package com.basketballsim.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.basketballsim.domain.Conference;
import com.basketballsim.service.PostseasonPlanner.Format;
import com.basketballsim.service.PostseasonPlanner.Tier;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class PostseasonPlannerTest {

    @Test
    void belowTwelveTeamsPerConferenceFourTeamsQualifyWithoutPlayIn() {
        assertEquals(new Format(4, false), PostseasonPlanner.formatFor(6));   // 24 teams
        assertEquals(new Format(4, false), PostseasonPlanner.formatFor(9));   // 36 teams
        assertEquals(new Format(4, false), PostseasonPlanner.formatFor(11));  // 44 teams (not offered, rule still holds)
    }

    @Test
    void fromTwelveTeamsPerConferenceEightQualifyAndSeedsSevenToTenPlayIn() {
        assertEquals(new Format(8, true), PostseasonPlanner.formatFor(12));   // 48 teams
        assertEquals(new Format(8, true), PostseasonPlanner.formatFor(15));   // 60 teams
        assertEquals(new Format(8, true), PostseasonPlanner.formatFor(21));   // 84 teams
    }

    @Test
    void everyOfferedTeamCountGetsAFormat() {
        for (int teams : SeasonService.allowedTeamCounts(90)) {
            Format format = PostseasonPlanner.formatFor(SeasonService.teamsPerConference(teams));
            assertEquals(teams / 4 >= 12, format.playIn(), "play-in rule for " + teams + " teams");
        }
    }

    @Test
    void roundNumbersFollowTheField() {
        Format small = new Format(4, false);
        assertEquals(2, small.conferenceRounds());
        assertEquals(3, small.semiRound());
        assertEquals(4, small.finalRound());
        Format big = new Format(8, true);
        assertEquals(3, big.conferenceRounds());
        assertEquals(4, big.semiRound());
        assertEquals(5, big.finalRound());
    }

    @Test
    void aConferenceNeedsAtLeastFourTeams() {
        assertThrows(IllegalArgumentException.class, () -> PostseasonPlanner.formatFor(3));
    }

    @Test
    void tiersOfTheSmallFormat() {
        Format small = new Format(4, false);
        assertEquals(Tier.PLAYOFFS, PostseasonPlanner.tierOf(1, small));
        assertEquals(Tier.PLAYOFFS, PostseasonPlanner.tierOf(4, small));
        assertEquals(Tier.OUT, PostseasonPlanner.tierOf(5, small));
    }

    @Test
    void tiersOfTheBigFormatHavePlayInOnSevenToTen() {
        Format big = new Format(8, true);
        assertEquals(Tier.PLAYOFFS, PostseasonPlanner.tierOf(6, big));
        assertEquals(Tier.PLAY_IN, PostseasonPlanner.tierOf(7, big));
        assertEquals(Tier.PLAY_IN, PostseasonPlanner.tierOf(10, big));
        assertEquals(Tier.OUT, PostseasonPlanner.tierOf(11, big));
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

    @Test
    void eastMeetsWestAndNorthMeetsSouthInTheSemifinals() {
        assertEquals(1, PostseasonPlanner.semiSlot(Conference.EAST));
        assertEquals(1, PostseasonPlanner.semiSlot(Conference.WEST));
        assertEquals(2, PostseasonPlanner.semiSlot(Conference.NORTH));
        assertEquals(2, PostseasonPlanner.semiSlot(Conference.SOUTH));
        assertTrue(PostseasonPlanner.semiFeedsSlotA(Conference.EAST));
        assertFalse(PostseasonPlanner.semiFeedsSlotA(Conference.WEST));
        assertTrue(PostseasonPlanner.semiFeedsSlotA(Conference.NORTH));
        assertFalse(PostseasonPlanner.semiFeedsSlotA(Conference.SOUTH));
    }
}
