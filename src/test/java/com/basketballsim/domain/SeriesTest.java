package com.basketballsim.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SeriesTest {

    private static Team team(long id, String name) {
        Team t = new Team();
        t.setId(id);
        t.setName(name);
        return t;
    }

    private final Team a = team(1, "A");
    private final Team b = team(2, "B");

    private Series bestOf(int games) {
        Series s = new Series(null, SeriesPhase.PLAYOFFS, Conference.EAST, 1, 1, games);
        s.setTeamA(a, 1);
        s.setTeamB(b, 8);
        s.setHomeCourtTeam(a);
        return s;
    }

    @Test
    void bestOfFiveUsesTwoTwoOneAndBestOfThreeAlternates() {
        boolean[] five = {true, true, false, false, true};
        for (int game = 1; game <= 5; game++) {
            assertEquals(five[game - 1], Series.hostsGame(5, game), "BO5 game " + game);
        }
        boolean[] three = {true, false, true};
        for (int game = 1; game <= 3; game++) {
            assertEquals(three[game - 1], Series.hostsGame(3, game), "BO3 game " + game);
        }
        assertEquals(3, bestOf(5).winsNeeded());
        assertEquals(2, bestOf(3).winsNeeded());
    }

    @Test
    void bestOfSevenUsesTheTwoTwoOneOneOnePattern() {
        boolean[] expected = {true, true, false, false, true, false, true};
        for (int game = 1; game <= 7; game++) {
            assertEquals(expected[game - 1], Series.hostsGame(7, game), "game " + game);
        }
    }

    @Test
    void aSingleGameIsHostedByTheBetterTeam() {
        assertTrue(Series.hostsGame(1, 1));
        Series s = bestOf(1);
        assertSame(a, s.hostOfGame(1));
    }

    @Test
    void hostOfGameFollowsHomeCourt() {
        Series s = bestOf(7);
        assertSame(a, s.hostOfGame(1));
        assertSame(b, s.hostOfGame(3));
        assertSame(a, s.hostOfGame(7));

        s.setHomeCourtTeam(b); // the other team has home court
        assertSame(b, s.hostOfGame(1));
        assertSame(a, s.hostOfGame(3));
    }

    @Test
    void firstToFourWinsABestOfSeven() {
        Series s = bestOf(7);
        assertEquals(4, s.winsNeeded());

        s.recordWin(a);
        s.recordWin(b);
        s.recordWin(a);
        s.recordWin(b);
        s.recordWin(b);
        assertFalse(s.isComplete());
        assertEquals(6, s.nextGameNumber());
        assertEquals("2–3", s.getScoreText());

        s.recordWin(b);
        assertTrue(s.isComplete());
        assertSame(b, s.getWinner());
        assertSame(a, s.loser());
        assertEquals("2–4", s.getScoreText());
    }

    @Test
    void aSingleGameSeriesEndsAtOnce() {
        Series s = bestOf(1);
        assertEquals(1, s.winsNeeded());

        s.recordWin(b);

        assertTrue(s.isComplete());
        assertSame(b, s.getWinner());
    }

    @Test
    void aDecidedSeriesRefusesMoreGamesAndStrangers() {
        Series s = bestOf(1);
        assertThrows(IllegalArgumentException.class, () -> s.recordWin(team(99, "Z")));
        s.recordWin(a);

        assertThrows(IllegalStateException.class, () -> s.recordWin(b));
    }

    @Test
    void slotsAreFilledOnceAndTheSeriesIsReadyWhenBothAreSet() {
        Series s = new Series(null, SeriesPhase.PLAYOFFS, null, 3, 1, 7);
        assertFalse(s.isReady());
        assertNull(s.getTeamA());

        s.setTeamA(a, 2);
        assertFalse(s.isReady());
        s.setTeamB(b, 2);
        assertTrue(s.isReady());
        assertEquals(2, s.seedOf(a));

        assertThrows(IllegalStateException.class, () -> s.setTeamA(b, 1));
    }
}
