package com.basketballsim.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GameTest {

    private static Game newGame() {
        return new Game(null, 1, null, null, null, 42L); // associations are irrelevant to these rules
    }

    @Test
    void aNewGameIsScheduled() {
        Game g = newGame();

        assertEquals(GameStatus.SCHEDULED, g.getStatus());
        assertFalse(g.isPlayed());
        assertFalse(g.isHomeWin());
    }

    @Test
    void playingStoresTheResult() {
        Game g = newGame();
        g.markPlayed(101, 99, 1);

        assertTrue(g.isPlayed());
        assertTrue(g.isHomeWin());
        assertEquals(101, g.getHomeScore());
        assertEquals(99, g.getAwayScore());
        assertEquals(1, g.getOvertimes());
    }

    @Test
    void aLevelScoreIsRejectedAndLeavesTheGameScheduled() {
        Game g = newGame();

        assertThrows(IllegalArgumentException.class, () -> g.markPlayed(100, 100, 0));
        assertFalse(g.isPlayed());
    }

    @Test
    void aPlayedGameCannotBePlayedAgain() {
        Game g = newGame();
        g.markPlayed(101, 99, 0);

        assertThrows(IllegalStateException.class, () -> g.markPlayed(80, 120, 0));
        assertEquals(101, g.getHomeScore()); // the first result is untouched
    }
}
