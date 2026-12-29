package com.basketballsim.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.basketballsim.domain.Conference;
import com.basketballsim.domain.Season;
import com.basketballsim.domain.Series;
import com.basketballsim.domain.SeriesPhase;
import com.basketballsim.domain.SeriesStage;
import com.basketballsim.domain.Team;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Pure rules of PostseasonService (bracket shape, advancing, home court) that need no database. */
class PostseasonServiceRulesTest {

    private static Team team(long id) {
        Team t = new Team();
        t.setId(id);
        t.setName("T" + id);
        return t;
    }

    private static Series series(Conference conference, Team a, int seedA, Team b, int seedB) {
        Series s = new Series(null, SeriesPhase.PLAYOFFS, conference, 1, 1, 7);
        s.setTeamA(a, seedA);
        s.setTeamB(b, seedB);
        return s;
    }

    @Test
    void insideAConferenceTheBetterSeedHasHomeCourtWhateverTheRecord() {
        Team a = team(1);
        Team b = team(2);
        Map<Long, Integer> rank = Map.of(1L, 9, 2L, 0); // b has the better record, but a has the better seed

        assertSame(a, PostseasonService.betterTeam(series(Conference.EAST, a, 2, b, 7), rank));
        assertSame(b, PostseasonService.betterTeam(series(Conference.EAST, a, 7, b, 2), rank));
    }

    @Test
    void acrossConferencesTheRegularSeasonRecordDecidesNotTheSeed() {
        Team east = team(1);
        Team west = team(2);
        Map<Long, Integer> rank = Map.of(1L, 1, 2L, 5); // east finished 2nd overall, west 6th

        assertSame(east, PostseasonService.betterTeam(series(null, east, 2, west, 1), rank));
        assertSame(west, PostseasonService.betterTeam(series(null, east, 2, west, 1), Map.of(1L, 7, 2L, 3)));
    }

    @Test
    void roundsAreNamedFromTheEnd() {
        assertEquals("Conference Finals", BracketView.roundLabel(3, 3));
        assertEquals("Conference Semifinals", BracketView.roundLabel(2, 3));
        assertEquals("First Round", BracketView.roundLabel(1, 3));
        assertEquals("Conference Finals", BracketView.roundLabel(2, 2));
        assertEquals("Conference Semifinals", BracketView.roundLabel(1, 2));
    }

    /** Seeds per conference for a field: team ids are conference * 100 + seed. */
    private static Map<Conference, List<Team>> seeds(int field) {
        Map<Conference, List<Team>> seeds = new EnumMap<>(Conference.class);
        for (Conference c : Conference.values()) {
            List<Team> list = new ArrayList<>();
            for (int seed = 1; seed <= field; seed++) {
                list.add(team(c.ordinal() * 100L + seed));
            }
            seeds.put(c, list);
        }
        return seeds;
    }

    private static Season season() {
        Season s = new Season();
        s.setId(1L);
        return s;
    }

    @Test
    void bracketOf4TeamsPerConferenceHasTwoConferenceRoundsSemisFinalsAndThirdPlace() {
        List<Series> all = PostseasonService.buildBracket(season(), SeriesPhase.CUP, 1, 4, seeds(4));

        assertEquals(4 * 3 + 2 + 1 + 1, all.size()); // 3 series per conference, 2 semis, Finals, third place
        Series third = all.stream().filter(s -> s.getStage() == SeriesStage.THIRD).findFirst().orElseThrow();
        assertEquals(1, third.getBestOf());
        assertNull(third.getConference());
        Series semi1 = all.stream().filter(s -> s.getStage() == SeriesStage.SEMI && s.getSlot() == 1).findFirst().orElseThrow();
        assertEquals(3, semi1.getRoundNo());
        Series finals = all.stream().filter(s -> s.getStage() == SeriesStage.FINAL).findFirst().orElseThrow();
        assertEquals(4, finals.getRoundNo());
        assertEquals(4, third.getRoundNo());
    }

    @Test
    void configuredSeriesLengthsReachTheBracket() {
        List<Series> playoffs = PostseasonService.buildBracket(season(), SeriesPhase.PLAYOFFS, PostseasonPlanner.PLAYOFF_BEST_OF, 4, seeds(4));
        List<Series> cup = PostseasonService.buildBracket(season(), SeriesPhase.CUP, CupPlanner.KNOCKOUT_BEST_OF, 4, seeds(4));

        assertEquals(3, PostseasonPlanner.PLAYOFF_BEST_OF);
        assertEquals(5, CupPlanner.KNOCKOUT_BEST_OF);
        for (Series s : playoffs) {
            assertEquals(s.getStage() == SeriesStage.THIRD ? PostseasonPlanner.THIRD_PLACE_BEST_OF : PostseasonPlanner.PLAYOFF_BEST_OF, s.getBestOf());
        }
        for (Series s : cup) {
            assertEquals(s.getStage() == SeriesStage.THIRD ? PostseasonPlanner.THIRD_PLACE_BEST_OF : CupPlanner.KNOCKOUT_BEST_OF, s.getBestOf());
        }
    }

    @Test
    void bracketOf8TeamsPerConferenceHasThreeConferenceRounds() {
        List<Series> all = PostseasonService.buildBracket(season(), SeriesPhase.PLAYOFFS, 7, 8, seeds(8));

        assertEquals(4 * 7 + 4, all.size()); // 7 series per conference + 2 semis + Finals + third place
        Series finals = all.stream().filter(s -> s.getStage() == SeriesStage.FINAL).findFirst().orElseThrow();
        assertEquals(5, finals.getRoundNo());
        assertEquals(7, finals.getBestOf());
        Series third = all.stream().filter(s -> s.getStage() == SeriesStage.THIRD).findFirst().orElseThrow();
        assertEquals(1, third.getBestOf()); // always a single game
    }

    /** Plays every ready, undecided series of the lowest open round; the better (lower id) team always wins. */
    private static boolean playRound(List<Series> all, Map<Long, Integer> rank) {
        int round = all.stream().filter(s -> !s.isComplete()).mapToInt(Series::getRoundNo).min().orElse(-1);
        if (round < 0) {
            return false;
        }
        for (Series s : all) {
            if (s.getRoundNo() == round && !s.isComplete()) {
                assertTrue(s.isReady(), "series of round " + round + " must have both teams");
                Team winner = s.getTeamA().getId() < s.getTeamB().getId() ? s.getTeamA() : s.getTeamB();
                while (!s.isComplete()) {
                    s.recordWin(winner);
                }
            }
        }
        PostseasonService.advanceBracket(all, all.get(0).getPhase(), rank);
        return true;
    }

    @Test
    void thePlayedBracketPutsSemifinalLosersInTheThirdPlaceGame() {
        List<Series> all = PostseasonService.buildBracket(season(), SeriesPhase.CUP, 1, 4, seeds(4));
        // the lower the team id the better the team: rank by id
        Map<Long, Integer> rank = new HashMap<>();
        seeds(4).values().forEach(list -> list.forEach(t -> rank.put(t.getId(), (int) t.getId().longValue())));

        while (playRound(all, rank)) {
            // keep playing rounds until everything is decided
        }

        Series finals = all.stream().filter(s -> s.getStage() == SeriesStage.FINAL).findFirst().orElseThrow();
        Series third = all.stream().filter(s -> s.getStage() == SeriesStage.THIRD).findFirst().orElseThrow();
        assertTrue(finals.isComplete());
        assertTrue(third.isComplete());
        // seed 1 of EAST (id 1) beats everyone: champion; seed 1 of WEST (id 101) wins its semifinal against... EAST
        assertEquals(1L, finals.getWinner().getId());
        // semifinal 1 = EAST v WEST, semifinal 2 = NORTH v SOUTH; winners: 1 and 201; Finals 1 v 201 -> 1; runner-up 201
        assertEquals(201L, finals.loser().getId());
        // semifinal losers: 101 (WEST champion) and 301 (SOUTH champion) play for third: 101 wins
        assertEquals(101L, third.getWinner().getId());
        assertEquals(301L, third.loser().getId());
    }

    @Test
    void semifinalsPairEastWithWestAndNorthWithSouth() {
        List<Series> all = PostseasonService.buildBracket(season(), SeriesPhase.PLAYOFFS, 7, 4, seeds(4));
        Map<Long, Integer> rank = new HashMap<>();
        seeds(4).values().forEach(list -> list.forEach(t -> rank.put(t.getId(), (int) t.getId().longValue())));
        // play both conference rounds
        playRound(all, rank);
        playRound(all, rank);

        Series semi1 = all.stream().filter(s -> s.getStage() == SeriesStage.SEMI && s.getSlot() == 1).findFirst().orElseThrow();
        Series semi2 = all.stream().filter(s -> s.getStage() == SeriesStage.SEMI && s.getSlot() == 2).findFirst().orElseThrow();
        assertEquals(1L, semi1.getTeamA().getId());    // EAST champion in slot A
        assertEquals(101L, semi1.getTeamB().getId());  // WEST champion in slot B
        assertEquals(201L, semi2.getTeamA().getId());  // NORTH champion
        assertEquals(301L, semi2.getTeamB().getId());  // SOUTH champion
        assertNotNull(semi1.getHomeCourtTeam());
        assertFalse(semi1.isComplete());
    }

    @Test
    void courtBracketViewSplitsTheHalvesAndFindsTheFinal() {
        List<Series> all = PostseasonService.buildBracket(season(), SeriesPhase.PLAYOFFS, 7, 8, seeds(8));
        BracketView view = BracketView.build(all, SeriesPhase.PLAYOFFS, s -> "", s -> null);

        assertEquals(2, view.left().size());
        assertEquals(Conference.EAST, view.left().get(0).conference());
        assertEquals(Conference.WEST, view.left().get(1).conference());
        assertEquals(Conference.NORTH, view.right().get(0).conference());
        assertEquals(Conference.SOUTH, view.right().get(1).conference());
        assertEquals(3, view.left().get(0).rounds().size());
        assertEquals(4, view.left().get(0).rounds().get(0).cards().size());
        assertEquals(2, view.semis().size());
        assertNotNull(view.finale());
        assertNotNull(view.thirdPlace());
        assertEquals("TBD", view.finale().status());
    }
}
