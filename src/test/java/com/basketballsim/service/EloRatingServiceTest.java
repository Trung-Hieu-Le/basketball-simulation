package com.basketballsim.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.basketballsim.domain.Team;
import org.junit.jupiter.api.Test;

class EloRatingServiceTest {

    @Test
    void equalTeamsExpectAHalfEach() {
        assertEquals(0.5, EloRatingService.expectedScore(1000, 1000), 1e-9);
    }

    @Test
    void aFavouriteIsExpectedToWinMoreOften() {
        assertTrue(EloRatingService.expectedScore(1200, 1000) > 0.7);
        assertEquals(1.0, EloRatingService.expectedScore(1200, 1000) + EloRatingService.expectedScore(1000, 1200), 1e-9);
    }

    @Test
    void anEvenGameMovesKOverTwoPoints() {
        int[] home = EloRatingService.changes(1000, 1000, true);
        assertEquals(EloRatingService.K_FACTOR / 2, home[0]); // 14
        assertEquals(-home[0], home[1]);
    }

    @Test
    void anUpsetMovesMoreThanTheExpectedWin() {
        int[] upset = EloRatingService.changes(1000, 1300, true);   // the underdog at home wins
        int[] expected = EloRatingService.changes(1300, 1000, true); // the favourite wins at home
        assertTrue(upset[0] > expected[0]);
        assertTrue(upset[0] > EloRatingService.K_FACTOR / 2);
    }

    @Test
    void theTwoChangesAlwaysCancelOut() {
        for (int a = 800; a <= 1400; a += 50) {
            for (int b = 800; b <= 1400; b += 70) {
                int[] c = EloRatingService.changes(a, b, a % 100 == 0);
                assertEquals(0, c[0] + c[1]);
            }
        }
    }

    @Test
    void applyResultUpdatesBothTeamsOnce() {
        Team home = new Team();
        Team away = new Team();
        new EloRatingService(null).applyResult(home, away, 101, 99);

        assertEquals(1014, home.getElo());
        assertEquals(986, away.getElo());
    }

    @Test
    void aNewTeamStartsAt1000() {
        assertEquals(1000, new Team().getElo());
        assertEquals(1000, EloRatingService.DEFAULT_ELO);
    }
}
