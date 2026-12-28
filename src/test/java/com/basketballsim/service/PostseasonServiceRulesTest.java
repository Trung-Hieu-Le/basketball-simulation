package com.basketballsim.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.basketballsim.domain.Conference;
import com.basketballsim.domain.Series;
import com.basketballsim.domain.SeriesPhase;
import com.basketballsim.domain.Team;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Pure rules of PostseasonService that need no database. */
class PostseasonServiceRulesTest {

    private static Team team(long id) {
        Team t = new Team();
        t.setId(id);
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
    void theFinalsGoByRegularSeasonRecordNotBySeed() {
        Team east = team(1);
        Team west = team(2);
        Map<Long, Integer> rank = Map.of(1L, 1, 2L, 5); // east finished 2nd overall, west 6th

        // west is the 1st seed of its conference, east only the 2nd: the record still decides
        assertSame(east, PostseasonService.betterTeam(series(null, east, 2, west, 1), rank));
        assertSame(west, PostseasonService.betterTeam(series(null, east, 2, west, 1), Map.of(1L, 7, 2L, 3)));
    }

    @Test
    void roundsAreNamedFromTheEnd() {
        assertEquals("Conference Finals", PostseasonService.roundName(3, 3));
        assertEquals("Conference Semifinals", PostseasonService.roundName(2, 3));
        assertEquals("First Round", PostseasonService.roundName(1, 3));
        assertEquals("Conference Finals", PostseasonService.roundName(1, 1));
        assertEquals("Conference Semifinals", PostseasonService.roundName(1, 2));
    }
}
