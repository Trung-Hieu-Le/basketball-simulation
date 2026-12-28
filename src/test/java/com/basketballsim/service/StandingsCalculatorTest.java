package com.basketballsim.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.basketballsim.domain.Conference;
import com.basketballsim.service.StandingsCalculator.GameScore;
import com.basketballsim.service.StandingsCalculator.Row;
import com.basketballsim.service.StandingsCalculator.TeamRef;
import java.util.List;
import org.junit.jupiter.api.Test;

class StandingsCalculatorTest {

    private static TeamRef team(long id, String name) {
        return new TeamRef(id, name, Conference.EAST, 1);
    }

    private static List<String> order(List<Row> rows) {
        return rows.stream().map(Row::name).toList();
    }

    @Test
    void countsWinsLossesAndPoints() {
        List<Row> rows = StandingsCalculator.compute(
                List.of(team(1, "A"), team(2, "B")),
                List.of(new GameScore(1, 2, 100, 90), new GameScore(2, 1, 95, 99)));

        Row a = rows.get(0);
        assertEquals("A", a.name());
        assertEquals(2, a.wins());
        assertEquals(0, a.losses());
        assertEquals(199, a.pointsFor());
        assertEquals(185, a.pointsAgainst());
        assertEquals(14, a.diff());
        assertEquals(1.0, a.pct(), 1e-12);
        assertEquals(0, rows.get(1).wins());
        assertEquals(2, rows.get(1).losses());
    }

    @Test
    void moreWinsRankFirst() {
        // C wins twice, B once, A none; B has the better point difference, which must not matter here
        List<Row> rows = StandingsCalculator.compute(
                List.of(team(1, "A"), team(2, "B"), team(3, "C")),
                List.of(new GameScore(3, 1, 80, 79), new GameScore(3, 1, 80, 79),
                        new GameScore(2, 1, 150, 60)));

        assertEquals(List.of("C", "B", "A"), order(rows));
    }

    @Test
    void equalWinsAreSplitByPointDifference() {
        // A and B both win once. A by 20, B by 5.
        List<Row> rows = StandingsCalculator.compute(
                List.of(team(1, "A"), team(2, "B"), team(3, "C")),
                List.of(new GameScore(1, 3, 120, 100), new GameScore(2, 3, 105, 100)));

        assertEquals(List.of("A", "B", "C"), order(rows));
    }

    @Test
    void equalWinsAndDifferenceAreSplitByPointsScored() {
        // A and B: one win each by 10; B scored more points. C and D are the opponents.
        List<Row> rows = StandingsCalculator.compute(
                List.of(team(1, "A"), team(2, "B"), team(3, "C"), team(4, "D")),
                List.of(new GameScore(1, 3, 100, 90), new GameScore(2, 4, 120, 110)));

        // B before A (more points scored); the two losers also tie on wins and difference (-10), D scored more
        assertEquals(List.of("B", "A", "D", "C"), order(rows));
    }

    @Test
    void everythingEqualFallsBackToTheTeamName() {
        List<Row> rows = StandingsCalculator.compute(
                List.of(team(1, "Zed"), team(2, "Alpha")), List.of());

        assertEquals(List.of("Alpha", "Zed"), order(rows));
    }

    @Test
    void scoresOfUnknownTeamsAreIgnored() {
        List<Row> rows = StandingsCalculator.compute(
                List.of(team(1, "A"), team(2, "B")), List.of(new GameScore(1, 99, 100, 90)));

        assertEquals(0, rows.get(0).games());
        assertEquals(0, rows.get(1).games());
    }
}
