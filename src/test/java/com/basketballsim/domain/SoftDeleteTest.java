package com.basketballsim.domain;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/** The soft-delete flag of teams and referees (the repositories filter on the same column). */
class SoftDeleteTest {

    @Test
    void aNewTeamIsActive() {
        assertFalse(new Team().isDeleted());
    }

    @Test
    void settingDeletedAtMarksATeamDeletedAndClearingRestoresIt() {
        Team team = new Team();
        team.setDeletedAt(LocalDateTime.now());
        assertTrue(team.isDeleted());

        team.setDeletedAt(null);
        assertFalse(team.isDeleted());
    }

    @Test
    void refereesFollowTheSameRule() {
        Referee referee = new Referee();
        assertFalse(referee.isDeleted());
        referee.setDeletedAt(LocalDateTime.now());
        assertTrue(referee.isDeleted());
        referee.setDeletedAt(null);
        assertFalse(referee.isDeleted());
    }

    @Test
    void aDeletedTeamKeepsItsRatingsForTheHistory() {
        Team team = new Team();
        team.setName("Old team");
        team.setElo(1234);
        team.setDeletedAt(LocalDateTime.now());

        assertTrue(team.isDeleted());
        assertTrue(team.getElo() == 1234);
        assertTrue(team.overall() > 0);
    }
}
