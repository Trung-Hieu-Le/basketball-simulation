package com.basketballsim.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.basketballsim.domain.SeriesStage;
import com.basketballsim.service.RegionBracketPlanner.Feed;
import com.basketballsim.service.RegionBracketPlanner.Plan;
import com.basketballsim.service.RegionBracketPlanner.Slot;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class RegionBracketPlannerTest {

    @Test
    void powerOfTwoFieldHasNoPlayIn() {
        Plan plan = RegionBracketPlanner.plan(8);
        assertEquals(8, plan.bracketSize());
        assertEquals(0, plan.directSpots());
        assertTrue(plan.playInPairs().isEmpty());
    }

    @Test
    void playInPairsBestAgainstWorst() {
        Plan plan = RegionBracketPlanner.plan(12); // pad 16, 4 direct seeds, bracket of 8
        assertEquals(8, plan.bracketSize());
        assertEquals(4, plan.directSpots());
        assertEquals(4, plan.playInPairs().size());
        assertEquals(5, plan.playInPairs().get(0)[0]);
        assertEquals(12, plan.playInPairs().get(0)[1]);
        assertEquals(8, plan.playInPairs().get(3)[0]);
        assertEquals(9, plan.playInPairs().get(3)[1]);

        Plan six = RegionBracketPlanner.plan(6);
        assertEquals(4, six.bracketSize());
        assertEquals(2, six.directSpots());
        assertEquals(2, six.playInPairs().size());
    }

    @Test
    void eightySevenTeamsNeedTwentyThreePlayInGames() {
        Plan plan = RegionBracketPlanner.plan(87);
        assertEquals(64, plan.bracketSize());
        assertEquals(41, plan.directSpots());
        assertEquals(23, plan.playInPairs().size());
        assertEquals(42, plan.playInPairs().get(0)[0]);
        assertEquals(87, plan.playInPairs().get(0)[1]);
        assertEquals(64, plan.playInPairs().get(22)[0]);
        assertEquals(65, plan.playInPairs().get(22)[1]);
    }

    @Test
    void bracketSeatsAreFilled() {
        // direct seeds + play-in winners must exactly fill the bracket
        for (int n = RegionBracketPlanner.MIN_TEAMS; n <= 130; n++) {
            Plan plan = RegionBracketPlanner.plan(n);
            assertEquals(plan.bracketSize(), plan.directSpots() + plan.playInPairs().size() + (plan.hasPlayIn() ? 0 : plan.bracketSize() - plan.directSpots()), "n=" + n);
            if (plan.hasPlayIn()) {
                assertEquals(plan.bracketSize(), plan.directSpots() + plan.playInPairs().size(), "n=" + n);
            }
        }
    }

    /** Every slot but the first Winner round is fed exactly twice (once as A, once as B); no feed points nowhere. */
    @Test
    void everySlotIsFedOnceAsAAndOnceAsB() {
        for (int k : new int[] {4, 8, 16, 32, 64}) {
            Plan plan = RegionBracketPlanner.plan(k);
            Set<String> keys = plan.slots().stream().map(Slot::key).collect(Collectors.toSet());
            Map<String, Integer> asA = new HashMap<>();
            Map<String, Integer> asB = new HashMap<>();
            for (Map<String, List<Feed>> feeds : List.of(plan.winnerFeeds(), plan.loserFeeds())) {
                for (Map.Entry<String, List<Feed>> e : feeds.entrySet()) {
                    assertTrue(keys.contains(e.getKey()), "unknown source " + e.getKey());
                    for (Feed f : e.getValue()) {
                        assertTrue(keys.contains(f.to()), "unknown target " + f.to() + " k=" + k);
                        (f.teamA() ? asA : asB).merge(f.to(), 1, Integer::sum);
                    }
                }
            }
            for (Slot slot : plan.slots()) {
                if (slot.stage() == SeriesStage.WINNER && slot.round() == 0) {
                    assertEquals(null, asA.get(slot.key()), "W1 is seeded, k=" + k);
                    continue;
                }
                assertEquals(1, asA.getOrDefault(slot.key(), 0), "slot A of " + slot.key() + " k=" + k);
                assertEquals(1, asB.getOrDefault(slot.key(), 0), "slot B of " + slot.key() + " k=" + k);
            }
        }
    }

    @Test
    void slotCountOfDoubleElimination() {
        // 8 teams: W1 4 + W2 2 + WF 1 + L1 2 + Lower semis 2 + 4th 1 + LF 1 + GF 1 = 14 games
        assertEquals(14, RegionBracketPlanner.plan(8).slots().size());
        // 4 teams: W1 2 + WF 1 + 4th 1 + LF 1 + GF 1 = 6 games
        assertEquals(6, RegionBracketPlanner.plan(4).slots().size());
    }

    @Test
    void firstRoundPairingsBestAgainstWorst() {
        List<int[]> p = RegionBracketPlanner.winnerFirstRoundPairings(8);
        assertEquals(4, p.size());
        assertEquals(1, p.get(0)[0]);
        assertEquals(8, p.get(0)[1]);
    }
}
