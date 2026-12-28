package com.basketballsim.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.basketballsim.domain.SeasonType;
import com.basketballsim.repo.ScoreLine;
import com.basketballsim.service.StatisticsCalculator.Champion;
import com.basketballsim.service.StatisticsCalculator.FinalResult;
import com.basketballsim.service.StatisticsCalculator.GuildTotals;
import com.basketballsim.service.StatisticsCalculator.Line;
import com.basketballsim.service.StatisticsCalculator.Medals;
import com.basketballsim.service.StatisticsCalculator.TeamInfo;
import com.basketballsim.service.StatisticsCalculator.TeamTotals;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StatisticsCalculatorTest {

    private static final TeamInfo A = new TeamInfo(1, "Alpha", List.of(10L), "Guild X");
    private static final TeamInfo B = new TeamInfo(2, "Beta", List.of(10L), "Guild X");
    private static final TeamInfo C = new TeamInfo(3, "Gamma", List.of(), null);

    private static ScoreLine game(long season, long home, long away, int hs, int as) {
        return new ScoreLine(season, home, away, hs, as);
    }

    @Test
    void allTimeSumsRecordsTitlesAndSeasons() {
        List<ScoreLine> games = List.of(
                game(1, 1, 2, 100, 90),   // Alpha beats Beta at home
                game(1, 2, 1, 80, 85),    // Alpha wins away
                game(2, 3, 1, 70, 60));   // Gamma beats Alpha, season 2
        FinalResult f1 = new FinalResult(1, 1, "S1", 1, 2); // Alpha champion, Beta lost the Finals
        FinalResult cup = new FinalResult(2, 2, "S2", 3, 1);

        List<TeamTotals> rows = StatisticsCalculator.allTime(List.of(A, B, C), games, List.of(f1), List.of(cup));

        TeamTotals alpha = rows.get(0); // most titles first
        assertEquals("Alpha", alpha.team().name());
        assertEquals(2, alpha.wins());
        assertEquals(1, alpha.losses());
        assertEquals(100 + 85 + 60, alpha.pointsFor());
        assertEquals(90 + 80 + 70, alpha.pointsAgainst());
        assertEquals(2, alpha.seasons());
        assertEquals(1, alpha.titles());
        assertEquals(0, alpha.cupTitles());

        TeamTotals beta = find(rows, "Beta");
        assertEquals(0, beta.wins());
        assertEquals(2, beta.losses());
        assertEquals(1, beta.seasons());
        assertEquals(1, beta.finalsLost());

        TeamTotals gamma = find(rows, "Gamma");
        assertEquals(1, gamma.wins());
        assertEquals(1, gamma.cupTitles());
    }

    @Test
    void teamWithoutGamesHasZeros() {
        TeamTotals row = StatisticsCalculator.allTime(List.of(C), List.of(), List.of(), List.of()).get(0);
        assertEquals(0, row.games());
        assertEquals(0.0, row.pct());
        assertEquals(0, row.seasons());
    }

    @Test
    void teamInTwoGuildsCountsInBoth() {
        TeamInfo both = new TeamInfo(5, "Both", List.of(10L, 20L), "Guild X, Other");
        Map<Long, String> names = new LinkedHashMap<>();
        names.put(10L, "Guild X");
        names.put(20L, "Other");
        List<TeamTotals> teams = StatisticsCalculator.allTime(List.of(both, new TeamInfo(6, "Other team", List.of(), null)), List.of(new ScoreLine(1L, 5L, 6L, 100, 90)),
                List.of(), List.of());
        List<GuildTotals> guilds = StatisticsCalculator.byGuild(names, teams);
        assertEquals(2, guilds.size());
        for (GuildTotals g : guilds) {
            assertEquals(1, g.teams());
            assertEquals(1, g.wins());
        }
    }

    @Test
    void guildTotalsSumMembersAndKeepEmptyGuilds() {
        List<ScoreLine> games = List.of(game(1, 1, 2, 100, 90), game(1, 3, 1, 70, 60));
        List<TeamTotals> teams = StatisticsCalculator.allTime(List.of(A, B, C), games,
                List.of(new FinalResult(1, 1, "S1", 1, 2)), List.of());
        Map<Long, String> names = new LinkedHashMap<>();
        names.put(10L, "Guild X");
        names.put(20L, "Empty guild");

        List<GuildTotals> guilds = StatisticsCalculator.byGuild(names, teams);

        GuildTotals x = guilds.get(0);
        assertEquals("Guild X", x.name());
        assertEquals(2, x.teams());
        assertEquals(1, x.wins());   // Alpha 1-1 (beat Beta, lost to Gamma), Beta 0-1 => 1 win, 2 losses
        assertEquals(2, x.losses());
        assertEquals(1, x.titles());
        GuildTotals empty = guilds.get(1);
        assertEquals(0, empty.teams());
        assertEquals(0, empty.games());
    }

    @Test
    void championsNewestSeasonFirstWithTheTopFour() {
        Map<Long, String> names = Map.of(1L, "Alpha", 2L, "Beta", 3L, "Gamma", 4L, "Delta");
        List<Champion> rows = StatisticsCalculator.champions(
                List.of(new FinalResult(1, 1, "S1", 1, 2, 3L, 4L)),
                List.of(new FinalResult(2, 2, "S2", 3, 1)),
                names);

        assertEquals(2, rows.size());
        assertEquals("S2", rows.get(0).seasonName());
        assertEquals(SeasonType.CUP, rows.get(0).type());
        assertEquals("Gamma", rows.get(0).first());
        assertNull(rows.get(0).third());
        assertEquals(SeasonType.LEAGUE, rows.get(1).type());
        assertEquals("Alpha", rows.get(1).first());
        assertEquals("Beta", rows.get(1).second());
        assertEquals("Gamma", rows.get(1).third());
        assertEquals("Delta", rows.get(1).fourth());
    }

    @Test
    void topFourFinishesAreCountedSeparatelyForLeagueAndCup() {
        TeamInfo d = new TeamInfo(4, "Delta", List.of(), null);
        FinalResult league = new FinalResult(1, 1, "S1", 1, 2, 3L, 4L);  // Alpha 1st, Beta 2nd, Gamma 3rd, Delta 4th
        FinalResult cup = new FinalResult(2, 2, "S2", 4, 3, 1L, 2L);     // Delta 1st, Gamma 2nd, Alpha 3rd, Beta 4th

        List<TeamTotals> rows = StatisticsCalculator.allTime(List.of(A, B, C, d), List.of(), List.of(league), List.of(cup));

        TeamTotals alpha = find(rows, "Alpha");
        assertEquals(new Medals(1, 0, 0, 0), alpha.league());
        assertEquals(new Medals(0, 0, 1, 0), alpha.cup());
        TeamTotals delta = find(rows, "Delta");
        assertEquals(new Medals(0, 0, 0, 1), delta.league());
        assertEquals(new Medals(1, 0, 0, 0), delta.cup());
        assertEquals(1, delta.cupTitles());
        assertEquals(0, delta.titles());
    }

    @Test
    void aThirdPlaceThatIsNotPlayedYetGivesNoThirdOrFourth() {
        List<TeamTotals> rows = StatisticsCalculator.allTime(List.of(A, B, C), List.of(),
                List.of(new FinalResult(1, 1, "S1", 1, 2)), List.of());

        assertEquals(new Medals(1, 0, 0, 0), find(rows, "Alpha").league());
        assertEquals(new Medals(0, 1, 0, 0), find(rows, "Beta").league());
        assertEquals(Medals.NONE, find(rows, "Gamma").league());
    }

    @Test
    void medalBoardOrdersByFirstThenSecondAndSkipsTeamsWithoutMedals() {
        TeamInfo d = new TeamInfo(4, "Delta", List.of(), null);
        List<TeamTotals> rows = StatisticsCalculator.allTime(List.of(A, B, C, d), List.of(),
                List.of(new FinalResult(1, 1, "S1", 1, 2, 3L, 4L), new FinalResult(2, 2, "S2", 2, 1, 4L, 3L)), List.of());

        List<TeamTotals> board = StatisticsCalculator.medalBoard(rows, true);

        assertEquals(4, board.size());
        assertEquals("Alpha", board.get(0).team().name()); // 1 first, 1 second, name wins the tie against Beta
        assertEquals("Beta", board.get(1).team().name());
        assertTrue(StatisticsCalculator.medalBoard(rows, false).isEmpty());
    }

    @Test
    void headToHeadIsFromTheFirstTeamsViewWhoeverIsHome() {
        List<ScoreLine> games = List.of(
                game(1, 1, 2, 100, 90),
                game(1, 2, 1, 80, 85),
                game(1, 2, 1, 99, 95),
                game(1, 1, 3, 50, 40)); // other opponent, ignored

        Line ab = StatisticsCalculator.headToHead(1, 2, games);
        assertEquals(2, ab.winsA());
        assertEquals(1, ab.winsB());
        assertEquals(100 + 85 + 95, ab.pointsA());
        assertEquals(90 + 80 + 99, ab.pointsB());

        Line ba = StatisticsCalculator.headToHead(2, 1, games);
        assertEquals(1, ba.winsA());
        assertEquals(2, ba.winsB());
        assertEquals(-ab.diff(), ba.diff());
    }

    private static TeamTotals find(List<TeamTotals> rows, String name) {
        return rows.stream().filter(r -> r.team().name().equals(name)).findFirst().orElseThrow();
    }
}
