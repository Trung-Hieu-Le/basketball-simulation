package com.basketballsim.service;

import com.basketballsim.domain.SeasonType;
import com.basketballsim.repo.ScoreLine;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pure statistics maths over already-loaded results (no database), so it can be unit tested by hand. */
public final class StatisticsCalculator {

    /** @param guildIds every guild the team is in (a team can be in several); guildName is their joined names or null */
    public record TeamInfo(long id, String name, List<Long> guildIds, String guildName) {
    }

    /**
     * The decided result of a season: Finals (winner = 1st, loser = 2nd) and, when it was played, the third-place game
     * (winner = 3rd, loser = 4th). thirdId/fourthId are null while the third-place game is still open.
     */
    public record FinalResult(long seasonId, int seasonNumber, String seasonName, long winnerId, long loserId,
                              Long thirdId, Long fourthId) {

        public FinalResult(long seasonId, int seasonNumber, String seasonName, long winnerId, long loserId) {
            this(seasonId, seasonNumber, seasonName, winnerId, loserId, null, null);
        }
    }

    /** How often a team finished 1st, 2nd, 3rd and 4th. */
    public record Medals(int first, int second, int third, int fourth) {

        public static final Medals NONE = new Medals(0, 0, 0, 0);

        public int total() {
            return first + second + third + fourth;
        }
    }

    /** All-time record of a team: games of the chosen type(s), plus Top-4 finishes in League and Cup seasons. */
    public record TeamTotals(TeamInfo team, int seasons, int wins, int losses, int pointsFor, int pointsAgainst,
                             Medals league, Medals cup) {

        /** League titles (1st place of a league season). */
        public int titles() {
            return league.first();
        }

        public int finalsLost() {
            return league.second();
        }

        public int cupTitles() {
            return cup.first();
        }

        public int games() {
            return wins + losses;
        }

        public double pct() {
            return games() == 0 ? 0.0 : wins / (double) games();
        }

        public int diff() {
            return pointsFor - pointsAgainst;
        }
    }

    public record GuildTotals(long guildId, String name, int teams, int wins, int losses, int titles, int cupTitles) {

        public int games() {
            return wins + losses;
        }

        public double pct() {
            return games() == 0 ? 0.0 : wins / (double) games();
        }
    }

    /** The Top 4 of one finished season (names; null = not decided). */
    public record Champion(long seasonId, int seasonNumber, String seasonName, SeasonType type,
                           String first, String second, String third, String fourth) {
    }

    /** Games between two teams, from team A's point of view. */
    public record Line(int winsA, int winsB, int pointsA, int pointsB) {

        public int games() {
            return winsA + winsB;
        }

        public int diff() {
            return pointsA - pointsB;
        }
    }

    private StatisticsCalculator() {
    }

    /** One row per team, best first: titles, wins, point difference, name. Teams with no games get zeros. */
    public static List<TeamTotals> allTime(Collection<TeamInfo> teams, Collection<ScoreLine> regular,
                                           Collection<FinalResult> playoffFinals, Collection<FinalResult> cupFinals) {
        Map<Long, int[]> t = new LinkedHashMap<>(); // wins, losses, pf, pa, league 1st-4th (4..7), cup 1st-4th (8..11)
        Map<Long, Set<Long>> seasons = new HashMap<>();
        for (TeamInfo team : teams) {
            t.put(team.id(), new int[12]);
            seasons.put(team.id(), new HashSet<>());
        }
        for (ScoreLine g : regular) {
            int[] home = t.get(g.homeId());
            int[] away = t.get(g.awayId());
            if (home == null || away == null || g.homeScore().equals(g.awayScore())) {
                continue;
            }
            boolean homeWon = g.homeScore() > g.awayScore();
            home[homeWon ? 0 : 1]++;
            away[homeWon ? 1 : 0]++;
            home[2] += g.homeScore();
            home[3] += g.awayScore();
            away[2] += g.awayScore();
            away[3] += g.homeScore();
            seasons.get(g.homeId()).add(g.seasonId());
            seasons.get(g.awayId()).add(g.seasonId());
        }
        medals(t, playoffFinals, 4);
        medals(t, cupFinals, 8);
        List<TeamTotals> rows = new ArrayList<>();
        for (TeamInfo team : teams) {
            int[] s = t.get(team.id());
            rows.add(new TeamTotals(team, seasons.get(team.id()).size(), s[0], s[1], s[2], s[3],
                    new Medals(s[4], s[5], s[6], s[7]), new Medals(s[8], s[9], s[10], s[11])));
        }
        rows.sort(Comparator.comparingInt(TeamTotals::titles).reversed()
                .thenComparing(Comparator.comparingInt(TeamTotals::wins).reversed())
                .thenComparing(Comparator.comparingInt(TeamTotals::diff).reversed())
                .thenComparing(r -> r.team().name()));
        return rows;
    }

    /**
     * "Most decorated": teams with at least one Top-4 finish in League (or Cup) seasons, most 1sts first, then 2nds,
     * 3rds, 4ths, then name. League and Cup are never summed together.
     */
    public static List<TeamTotals> medalBoard(Collection<TeamTotals> totals, boolean league) {
        java.util.function.Function<TeamTotals, Medals> pick = t -> league ? t.league() : t.cup();
        return totals.stream().filter(t -> pick.apply(t).total() > 0)
                .sorted(Comparator.comparingInt((TeamTotals t) -> pick.apply(t).first()).reversed()
                        .thenComparing(Comparator.comparingInt((TeamTotals t) -> pick.apply(t).second()).reversed())
                        .thenComparing(Comparator.comparingInt((TeamTotals t) -> pick.apply(t).third()).reversed())
                        .thenComparing(Comparator.comparingInt((TeamTotals t) -> pick.apply(t).fourth()).reversed())
                        .thenComparing(t -> t.team().name()))
                .toList();
    }

    private static void medals(Map<Long, int[]> t, Collection<FinalResult> results, int offset) {
        for (FinalResult f : results) {
            bump(t, f.winnerId(), offset);
            bump(t, f.loserId(), offset + 1);
            if (f.thirdId() != null) {
                bump(t, f.thirdId(), offset + 2);
            }
            if (f.fourthId() != null) {
                bump(t, f.fourthId(), offset + 3);
            }
        }
    }

    /**
     * Sums the member teams of each guild (current membership). A team in several guilds counts in each of them, so
     * the guild rows can add up to more than the league total. Guilds without teams appear with zeros.
     */
    public static List<GuildTotals> byGuild(Map<Long, String> guildNames, Collection<TeamTotals> teams) {
        Map<Long, int[]> g = new LinkedHashMap<>(); // teams, wins, losses, titles, cupTitles
        for (Long id : guildNames.keySet()) {
            g.put(id, new int[5]);
        }
        for (TeamTotals row : teams) {
            for (Long gid : row.team().guildIds()) {
                int[] s = g.get(gid);
                if (s == null) {
                    continue;
                }
                s[0]++;
                s[1] += row.wins();
                s[2] += row.losses();
                s[3] += row.titles();
                s[4] += row.cupTitles();
            }
        }
        List<GuildTotals> rows = new ArrayList<>();
        for (Map.Entry<Long, String> e : guildNames.entrySet()) {
            int[] s = g.get(e.getKey());
            rows.add(new GuildTotals(e.getKey(), e.getValue(), s[0], s[1], s[2], s[3], s[4]));
        }
        rows.sort(Comparator.comparingInt(GuildTotals::titles).reversed()
                .thenComparing(Comparator.comparingInt(GuildTotals::wins).reversed())
                .thenComparing(GuildTotals::name));
        return rows;
    }

    /** One row per season with a decided Finals (or Cup final), newest season first, with its Top 4. */
    public static List<Champion> champions(Collection<FinalResult> playoffFinals, Collection<FinalResult> cupFinals,
                                           Map<Long, String> teamNames) {
        return champions(playoffFinals, cupFinals, SeasonType.CUP, teamNames);
    }

    /** @param cupType the type the second list belongs to (CUP, or REGION for the region statistics page) */
    public static List<Champion> champions(Collection<FinalResult> playoffFinals, Collection<FinalResult> cupFinals,
                                           SeasonType cupType, Map<Long, String> teamNames) {
        List<Champion> rows = new ArrayList<>();
        for (FinalResult f : playoffFinals) {
            rows.add(champion(f, SeasonType.LEAGUE, teamNames));
        }
        for (FinalResult f : cupFinals) {
            rows.add(champion(f, cupType, teamNames));
        }
        rows.sort(Comparator.comparingInt(Champion::seasonNumber).reversed());
        return rows;
    }

    private static Champion champion(FinalResult f, SeasonType type, Map<Long, String> names) {
        return new Champion(f.seasonId(), f.seasonNumber(), f.seasonName(), type, names.get(f.winnerId()),
                names.get(f.loserId()), f.thirdId() == null ? null : names.get(f.thirdId()),
                f.fourthId() == null ? null : names.get(f.fourthId()));
    }

    /** Record of team {@code a} against team {@code b} over the given games (either team may be home). */
    public static Line headToHead(long a, long b, Collection<ScoreLine> lines) {
        int winsA = 0;
        int winsB = 0;
        int pointsA = 0;
        int pointsB = 0;
        for (ScoreLine g : lines) {
            boolean aHome = g.homeId() == a && g.awayId() == b;
            boolean aAway = g.homeId() == b && g.awayId() == a;
            if ((!aHome && !aAway) || g.homeScore().equals(g.awayScore())) {
                continue;
            }
            int scoreA = aHome ? g.homeScore() : g.awayScore();
            int scoreB = aHome ? g.awayScore() : g.homeScore();
            pointsA += scoreA;
            pointsB += scoreB;
            if (scoreA > scoreB) {
                winsA++;
            } else {
                winsB++;
            }
        }
        return new Line(winsA, winsB, pointsA, pointsB);
    }

    private static void bump(Map<Long, int[]> t, long teamId, int index) {
        int[] s = t.get(teamId);
        if (s != null) {
            s[index]++;
        }
    }
}
