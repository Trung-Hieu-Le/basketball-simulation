package com.basketballsim.service;

import com.basketballsim.domain.Conference;
import com.basketballsim.service.StandingsCalculator.Row;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure rules of the NBA Cup. Each division is a group (6 groups); the winner of every group qualifies, plus one wild
 * card per conference: its best non-winner by cup record. That leaves 4 teams per conference, seeded by cup record,
 * for a fixed single-game bracket (1v4, 2v3, then the conference final), and the Finals between the conferences.
 */
public final class CupPlanner {

    public static final int MIN_TEAMS_PER_GROUP = 2;
    public static final int KNOCKOUT_BEST_OF = 1;
    public static final int KNOCKOUT_TEAMS_PER_CONFERENCE = 4;

    private CupPlanner() {
    }

    public static boolean isAvailable(int seasonTeamCount) {
        return seasonTeamCount / SeasonService.GROUPS >= MIN_TEAMS_PER_GROUP;
    }

    /**
     * @param cupRanking every team of the season, best cup record first (see {@link StandingsCalculator#compute})
     * @return for each conference the team ids of its 4 qualifiers, best cup record first (= knockout seed order)
     */
    public static Map<Conference, List<Long>> qualifiers(List<Row> cupRanking) {
        Set<String> groupsSeen = new HashSet<>();
        Set<Long> groupWinners = new HashSet<>();
        for (Row row : cupRanking) {
            if (groupsSeen.add(row.conference() + "/" + row.division())) {
                groupWinners.add(row.teamId()); // the first row of a group in ranking order is its winner
            }
        }

        Map<Conference, List<Long>> result = new EnumMap<>(Conference.class);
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
            }
            List<Long> ordered = new ArrayList<>();
            for (Row row : cupRanking) {
                if (picked.contains(row.teamId())) {
                    ordered.add(row.teamId());
                }
            }
            result.put(conference, ordered);
        }
        return result;
    }
}
