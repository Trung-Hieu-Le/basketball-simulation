package com.basketballsim.service;

import com.basketballsim.domain.Conference;
import com.basketballsim.domain.Season;
import com.basketballsim.domain.SeasonTeam;
import com.basketballsim.domain.Team;
import com.basketballsim.engine.SeasonMeta;
import com.basketballsim.repo.SeasonRepository;
import com.basketballsim.repo.SeasonTeamRepository;
import com.basketballsim.repo.TeamRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Season structure: 2 conferences x 3 divisions, so the team count is always a multiple of 6.
 * The strongest N teams are taken and dealt out in a snake order so all six groups are balanced.
 */
@Service
public class SeasonService {

    public static final int GROUPS = 6;
    public static final int CONFERENCES = 2;
    public static final int DIVISIONS_PER_CONFERENCE = 3;

    private final SeasonRepository seasons;
    private final SeasonTeamRepository seasonTeams;
    private final TeamRepository teams;

    public SeasonService(SeasonRepository seasons, SeasonTeamRepository seasonTeams, TeamRepository teams) {
        this.seasons = seasons;
        this.seasonTeams = seasonTeams;
        this.teams = teams;
    }

    public static boolean isValidTeamCount(int teamCount) {
        return teamCount >= GROUPS && teamCount % GROUPS == 0;
    }

    /** Team counts offered in the "new season" select: 6, 12, 18 ... up to the number of teams that exist. */
    public static List<Integer> allowedTeamCounts(long availableTeams) {
        List<Integer> counts = new ArrayList<>();
        for (int count = GROUPS; count <= availableTeams; count += GROUPS) {
            counts.add(count);
        }
        return counts;
    }

    /** @param meta the season meta, or null to draw one at random */
    @Transactional
    public Season create(int teamCount, SeasonMeta meta) {
        if (!isValidTeamCount(teamCount)) {
            throw new IllegalArgumentException("Team count must be a multiple of " + GROUPS + " (at least " + GROUPS + ").");
        }
        long available = teams.count();
        if (teamCount > available) {
            throw new IllegalArgumentException("Only " + available + " teams exist, cannot create a " + teamCount + "-team season.");
        }

        Season season = new Season();
        season.setSeasonNumber(seasons.maxSeasonNumber() + 1);
        season.setName("Season " + season.getSeasonNumber());
        season.setTeamCount(teamCount);
        season.setMeta(meta != null ? meta : randomMeta());
        seasons.save(season);

        List<Team> picked = teams.findAll().stream()
                .sorted(Comparator.comparingDouble(Team::overall).reversed().thenComparing(Team::getName))
                .limit(teamCount)
                .toList();

        List<SeasonTeam> rows = new ArrayList<>();
        for (int i = 0; i < picked.size(); i++) {
            int group = snakeGroup(i);
            Conference conference = group < DIVISIONS_PER_CONFERENCE ? Conference.EAST : Conference.WEST;
            int division = group % DIVISIONS_PER_CONFERENCE + 1;
            rows.add(new SeasonTeam(season, picked.get(i), conference, division));
        }
        seasonTeams.saveAll(rows);
        return season;
    }

    private static SeasonMeta randomMeta() {
        SeasonMeta[] all = SeasonMeta.values();
        return all[ThreadLocalRandom.current().nextInt(all.length)];
    }

    /** Group 0..5 for the i-th ranked team: 0,1,2,3,4,5, 5,4,3,2,1,0, 0,1,... */
    static int snakeGroup(int rank) {
        int row = rank / GROUPS;
        int col = rank % GROUPS;
        return row % 2 == 0 ? col : GROUPS - 1 - col;
    }

    /** Teams of a season grouped as "East - Division 1" ... "West - Division 3", in that order. */
    @Transactional(readOnly = true)
    public Map<String, List<SeasonTeam>> groupedTeams(Long seasonId) {
        Map<String, List<SeasonTeam>> grouped = new LinkedHashMap<>();
        for (SeasonTeam st : seasonTeams.findBySeasonIdOrderByConferenceAscDivisionAsc(seasonId)) {
            String key = st.getConference().getLabel() + " - Division " + st.getDivision();
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(st);
        }
        grouped.values().forEach(list -> list.sort(Comparator.comparingDouble((SeasonTeam s) -> s.getTeam().overall()).reversed()));
        return grouped;
    }
}
