package com.basketballsim.service;

import com.basketballsim.domain.Conference;
import com.basketballsim.service.StandingsCalculator.Row;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure rules of the NBA Cup. Each division is a group (12 groups, single round robin); the winner of every group
 * qualifies, plus one wild card per conference: its best non-winner by cup record (wins, point difference, points
 * scored, ELO; the ranking passed in is already in that order). That leaves exactly 4 teams per conference, seeded by
 * cup record, for a fixed best-of-5 bracket (1v4, 2v3, the conference final, then the cross-conference semifinals,
 * the Final, plus a single third-place game; see {@link PostseasonPlanner}).
 */
public final class CupPlanner {

    public static final int MIN_TEAMS_PER_GROUP = 2;
    public static final int KNOCKOUT_BEST_OF = 5;
    public static final int KNOCKOUT_TEAMS_PER_CONFERENCE = 4;

    /**
     * @param byConference the 4 qualifiers of each conference, best cup record first (= knockout seed order)
     * @param groupWinners ids of the teams that won their group
     * @param wildCards    ids of the wild cards (one per conference)
     */
    public record Qualified(Map<Conference, List<Long>> byConference, Set<Long> groupWinners, Set<Long> wildCards) {
    }

    private CupPlanner() {
    }

    public static boolean isAvailable(int seasonTeamCount) {
        return seasonTeamCount / SeasonService.GROUPS >= MIN_TEAMS_PER_GROUP;
    }

    /** @return for each conference the team ids of its 4 qualifiers, best cup record first (= knockout seed order) */
    public static Map<Conference, List<Long>> qualifiers(List<Row> cupRanking) {
        return qualify(cupRanking).byConference();
    }

    /** @param cupRanking every team of the season, best cup record first */
    public static Qualified qualify(List<Row> cupRanking) {
        Set<String> groupsSeen = new HashSet<>();
        Set<Long> groupWinners = new LinkedHashSet<>();
        for (Row row : cupRanking) {
            if (groupsSeen.add(row.conference() + "/" + row.division())) {
                groupWinners.add(row.teamId()); // the first row of a group in ranking order is its winner
            }
        }

        Map<Conference, List<Long>> result = new EnumMap<>(Conference.class);
        Set<Long> wildCards = new LinkedHashSet<>();
        for (Conference conference : Conference.values()) {
            Set<Long> picked = new HashSet<>();
            Long wildCard = null;
            for (Row row : cupRanking) {
                if (row.conference() != conference) {
                    continue;
                }
                if (groupWinners.contains(row.teamId())) {
                    picked.add(row.teamId());
                } else if (wildCard == null) {
                    wildCard = row.teamId(); // best non-winner of this conference
                }
            }
            if (wildCard != null) {
                picked.add(wildCard);
                wildCards.add(wildCard);
            }
            List<Long> ordered = new ArrayList<>();
            for (Row row : cupRanking) {
                if (picked.contains(row.teamId())) {
                    ordered.add(row.teamId());
                }
            }
            result.put(conference, ordered);
        }
        return new Qualified(result, groupWinners, wildCards);
    }
}
