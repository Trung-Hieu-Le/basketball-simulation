package com.basketballsim.service;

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
import java.util.TreeMap;

/** Pure statistics maths over already-loaded results (no database), so it can be unit tested by hand. */
public final class StatisticsCalculator {

    public record TeamInfo(long id, String name, Long guildId, String guildName) {
    }

    /** The decided final of a season: Finals of the playoffs, or the final of the NBA Cup. */
    public record FinalResult(long seasonId, int seasonNumber, String seasonName, long winnerId, long loserId) {
    }

    /** All-time record of a team: regular-season games only, plus titles. */
    public record TeamTotals(TeamInfo team, int seasons, int wins, int losses, int pointsFor, int pointsAgainst,
                             int titles, int finalsLost, int cupTitles) {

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

    public record Champion(long seasonId, int seasonNumber, String seasonName,
                           String champion, String runnerUp, String cupChampion) {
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
        Map<Long, int[]> t = new LinkedHashMap<>(); // wins, losses, pf, pa, titles, finalsLost, cupTitles
        Map<Long, Set<Long>> seasons = new HashMap<>();
        for (TeamInfo team : teams) {
            t.put(team.id(), new int[7]);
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
        for (FinalResult f : playoffFinals) {
            bump(t, f.winnerId(), 4);
            bump(t, f.loserId(), 5);
        }
        for (FinalResult f : cupFinals) {
            bump(t, f.winnerId(), 6);
        }
        List<TeamTotals> rows = new ArrayList<>();
        for (TeamInfo team : teams) {
            int[] s = t.get(team.id());
            rows.add(new TeamTotals(team, seasons.get(team.id()).size(), s[0], s[1], s[2], s[3], s[4], s[5], s[6]));
        }
        rows.sort(Comparator.comparingInt(TeamTotals::titles).reversed()
                .thenComparing(Comparator.comparingInt(TeamTotals::wins).reversed())
                .thenComparing(Comparator.comparingInt(TeamTotals::diff).reversed())
                .thenComparing(r -> r.team().name()));
        return rows;
    }

    /** Sums the member teams of each guild (current membership). Guilds without teams appear with zeros. */
    public static List<GuildTotals> byGuild(Map<Long, String> guildNames, Collection<TeamTotals> teams) {
        Map<Long, int[]> g = new LinkedHashMap<>(); // teams, wins, losses, titles, cupTitles
        for (Long id : guildNames.keySet()) {
            g.put(id, new int[5]);
        }
        for (TeamTotals row : teams) {
            Long gid = row.team().guildId();
            int[] s = gid == null ? null : g.get(gid);
            if (s == null) {
                continue;
            }
            s[0]++;
            s[1] += row.wins();
            s[2] += row.losses();
            s[3] += row.titles();
            s[4] += row.cupTitles();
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

    /** One row per season that has a decided Finals or Cup final, newest season first. */
    public static List<Champion> champions(Collection<FinalResult> playoffFinals, Collection<FinalResult> cupFinals,
                                           Map<Long, String> teamNames) {
        record Info(int number, String name) {
        }
        Map<Long, Info> seasons = new TreeMap<>();
        Map<Long, FinalResult> finals = new HashMap<>();
        Map<Long, FinalResult> cups = new HashMap<>();
        for (FinalResult f : playoffFinals) {
            seasons.put(f.seasonId(), new Info(f.seasonNumber(), f.seasonName()));
            finals.put(f.seasonId(), f);
        }
        for (FinalResult f : cupFinals) {
            seasons.put(f.seasonId(), new Info(f.seasonNumber(), f.seasonName()));
            cups.put(f.seasonId(), f);
        }
        List<Champion> rows = new ArrayList<>();
        for (Map.Entry<Long, Info> e : seasons.entrySet()) {
            FinalResult f = finals.get(e.getKey());
            FinalResult c = cups.get(e.getKey());
            rows.add(new Champion(e.getKey(), e.getValue().number(), e.getValue().name(),
                    f == null ? null : teamNames.get(f.winnerId()),
                    f == null ? null : teamNames.get(f.loserId()),
                    c == null ? null : teamNames.get(c.winnerId())));
        }
        rows.sort(Comparator.comparingInt(Champion::seasonNumber).reversed());
        return rows;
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
