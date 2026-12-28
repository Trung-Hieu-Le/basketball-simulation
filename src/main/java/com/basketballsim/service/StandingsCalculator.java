package com.basketballsim.service;

import com.basketballsim.domain.Conference;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Standings computed from played games only (nothing is stored, so they can never drift from the results).
 * Order: wins (desc), point difference (desc), points scored (desc), team name.
 */
public final class StandingsCalculator {

    public record TeamRef(long teamId, String name, Conference conference, int division) {
    }

    public record GameScore(long homeId, long awayId, int homeScore, int awayScore) {
    }

    public record Row(long teamId, String name, Conference conference, int division,
                      int wins, int losses, int pointsFor, int pointsAgainst) {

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

    /** Wins, point difference, points scored (no name tie-break, so callers can add their own). */
    public static final Comparator<Row> ORDER_WITHOUT_NAME = Comparator
            .comparingInt(Row::wins).reversed()
            .thenComparing(Comparator.comparingInt(Row::diff).reversed())
            .thenComparing(Comparator.comparingInt(Row::pointsFor).reversed());

    public static final Comparator<Row> ORDER = ORDER_WITHOUT_NAME.thenComparing(Row::name);

    private StandingsCalculator() {
    }

    /** One row per team, best first (a basketball game has no draws). Scores of unknown teams are ignored. */
    public static List<Row> compute(Collection<TeamRef> teams, Collection<GameScore> games) {
        Map<Long, int[]> totals = new LinkedHashMap<>(); // wins, losses, pointsFor, pointsAgainst
        for (TeamRef t : teams) {
            totals.put(t.teamId(), new int[4]);
        }
        for (GameScore g : games) {
            int[] home = totals.get(g.homeId());
            int[] away = totals.get(g.awayId());
            if (home == null || away == null || g.homeScore() == g.awayScore()) {
                continue;
            }
            boolean homeWon = g.homeScore() > g.awayScore();
            home[homeWon ? 0 : 1]++;
            away[homeWon ? 1 : 0]++;
            home[2] += g.homeScore();
            home[3] += g.awayScore();
            away[2] += g.awayScore();
            away[3] += g.homeScore();
        }
        List<Row> rows = new ArrayList<>();
        for (TeamRef t : teams) {
            int[] s = totals.get(t.teamId());
            rows.add(new Row(t.teamId(), t.name(), t.conference(), t.division(), s[0], s[1], s[2], s[3]));
        }
        rows.sort(ORDER);
        return rows;
    }
}
