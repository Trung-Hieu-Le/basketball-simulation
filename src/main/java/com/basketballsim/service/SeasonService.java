package com.basketballsim.service;

import com.basketballsim.domain.Conference;
import com.basketballsim.domain.Season;
import com.basketballsim.domain.SeasonTeam;
import com.basketballsim.domain.SeasonType;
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
import java.util.function.Function;
import java.util.function.ToIntFunction;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Season structure: 4 conferences (EAST, WEST, NORTH, SOUTH) x 3 divisions = 12 groups, so the team count is a
 * multiple of 12 (at least 24, at most 84). Teams are ordered by ELO (best first) and dealt out in a snake order over
 * the 12 groups, so every group gets a balanced mix and a new season does not repeat the same draw once ELO moves.
 */
@Service
public class SeasonService {

    public static final int CONFERENCES = 4;
    public static final int DIVISIONS_PER_CONFERENCE = 3;
    public static final int GROUPS = CONFERENCES * DIVISIONS_PER_CONFERENCE;
    public static final int MIN_TEAM_COUNT = 2 * GROUPS;
    public static final int MAX_TEAM_COUNT = 7 * GROUPS;

    private final SeasonRepository seasons;
    private final SeasonTeamRepository seasonTeams;
    private final TeamRepository teams;

    public SeasonService(SeasonRepository seasons, SeasonTeamRepository seasonTeams, TeamRepository teams) {
        this.seasons = seasons;
        this.seasonTeams = seasonTeams;
        this.teams = teams;
    }

    public static boolean isValidTeamCount(int teamCount) {
        return teamCount >= MIN_TEAM_COUNT && teamCount <= MAX_TEAM_COUNT && teamCount % GROUPS == 0;
    }

    /** Teams per conference for a valid team count (e.g. 60 -> 15). */
    public static int teamsPerConference(int teamCount) {
        return teamCount / CONFERENCES;
    }

    /** Team counts of the "new season" select: 24, 36 ... up to 84 and up to the number of active teams. */
    public static List<Integer> allowedTeamCounts(long availableTeams) {
        List<Integer> counts = new ArrayList<>();
        for (int count = MIN_TEAM_COUNT; count <= MAX_TEAM_COUNT && count <= availableTeams; count += GROUPS) {
            counts.add(count);
        }
        return counts;
    }

    /** Top-N by ELO. */
    @Transactional
    public Season create(SeasonType type, int teamCount, SeasonMeta meta) {
        return create(type, teamCount, meta, null);
    }

    /**
     * @param meta    the season meta, or null to draw one at random
     * @param teamIds teams picked by hand (exactly {@code teamCount}, no duplicates, none deleted); null/empty = the
     *                {@code teamCount} active teams with the highest ELO
     */
    @Transactional
    public Season create(SeasonType type, int teamCount, SeasonMeta meta, List<Long> teamIds) {
        if (!isValidTeamCount(teamCount)) {
            throw new IllegalArgumentException("Team count must be a multiple of " + GROUPS + " between "
                    + MIN_TEAM_COUNT + " and " + MAX_TEAM_COUNT + ".");
        }
        long available = teams.countByDeletedAtIsNull();
        if (teamCount > available) {
            throw new IllegalArgumentException("Only " + available + " teams exist, cannot create a " + teamCount + "-team season.");
        }

        boolean manual = teamIds != null && !teamIds.isEmpty();
        List<Team> candidates;
        if (manual) {
            if (teamIds.stream().distinct().count() != teamIds.size()) {
                throw new IllegalArgumentException("A team was selected twice.");
            }
            if (teamIds.size() != teamCount) {
                throw new IllegalArgumentException("Selected " + teamIds.size() + " teams but the season needs " + teamCount + ".");
            }
            candidates = teams.findAllByIdInAndDeletedAtIsNull(teamIds);
            if (candidates.size() != teamCount) {
                throw new IllegalArgumentException("A selected team no longer exists or was deleted.");
            }
        } else {
            candidates = teams.findAllByDeletedAtIsNullOrderByNameAsc();
        }

        Season season = new Season();
        season.setType(type == null ? SeasonType.LEAGUE : type);
        season.setSeasonNumber(seasons.maxSeasonNumber() + 1);
        season.setName((season.getType() == SeasonType.CUP ? "Cup " : "Season ") + season.getSeasonNumber());
        season.setTeamCount(teamCount);
        season.setMeta(meta != null ? meta : randomMeta());
        seasons.save(season);

        List<Team> picked = candidates.stream().sorted(ELO_ORDER).limit(teamCount).toList();
        List<SeasonTeam> rows = new ArrayList<>();
        for (int i = 0; i < picked.size(); i++) {
            int group = snakeGroup(i);
            rows.add(new SeasonTeam(season, picked.get(i), conferenceOfGroup(group), divisionOfGroup(group)));
        }
        seasonTeams.saveAll(rows);
        return season;
    }

    /** The number the next created season will get (shown read-only on the create form). */
    @Transactional(readOnly = true)
    public int nextSeasonNumber() {
        return seasons.maxSeasonNumber() + 1;
    }

    /**
     * REGION season: the hand-picked teams (at least 4, no upper limit); {@code teamCount} is the number picked.
     * No conferences: seed 1 is the best ELO and decides the bracket and home court.
     */
    @Transactional
    public Season createRegion(int teamCount, SeasonMeta meta, List<Long> teamIds) {
        if (teamCount < RegionBracketPlanner.MIN_TEAMS) {
            throw new IllegalArgumentException("A region season needs at least " + RegionBracketPlanner.MIN_TEAMS + " teams.");
        }
        long available = teams.countByDeletedAtIsNull();
        if (teamCount > available) {
            throw new IllegalArgumentException("Only " + available + " teams exist, cannot create a " + teamCount + "-team season.");
        }
        boolean manual = teamIds != null && !teamIds.isEmpty();
        List<Team> candidates;
        if (manual) {
            if (teamIds.stream().distinct().count() != teamIds.size()) {
                throw new IllegalArgumentException("A team was selected twice.");
            }
            if (teamIds.size() != teamCount) {
                throw new IllegalArgumentException("Selected " + teamIds.size() + " teams but the season needs " + teamCount + ".");
            }
            candidates = teams.findAllByIdInAndDeletedAtIsNull(teamIds);
            if (candidates.size() != teamCount) {
                throw new IllegalArgumentException("A selected team no longer exists or was deleted.");
            }
        } else {
            candidates = teams.findAllByDeletedAtIsNullOrderByNameAsc();
        }
        Season season = new Season();
        season.setType(SeasonType.REGION);
        season.setSeasonNumber(seasons.maxSeasonNumber() + 1);
        season.setName("Region " + season.getSeasonNumber());
        season.setTeamCount(teamCount);
        season.setMeta(meta != null ? meta : randomMeta());
        seasons.save(season);

        List<Team> picked = candidates.stream().sorted(ELO_ORDER).limit(teamCount).toList();
        List<SeasonTeam> rows = new ArrayList<>();
        for (int i = 0; i < picked.size(); i++) {
            rows.add(SeasonTeam.seeded(season, picked.get(i), i + 1));
        }
        seasonTeams.saveAll(rows);
        return season;
    }

    /** ELO descending; ties by overall rating, then name (so the draw is deterministic). */
    static final Comparator<Team> ELO_ORDER = Comparator.comparingInt(Team::getElo).reversed()
            .thenComparing(Comparator.comparingDouble(Team::overall).reversed())
            .thenComparing(Team::getName);

    private static SeasonMeta randomMeta() {
        SeasonMeta[] all = SeasonMeta.values();
        return all[ThreadLocalRandom.current().nextInt(all.length)];
    }

    /**
     * Group 0..11 for the i-th ranked team (snake): 0..11, 11..0, 0..11 ... Group g is conference g / 3 (EAST, WEST,
     * NORTH, SOUTH) and division g % 3 + 1.
     */
    static int snakeGroup(int rank) {
        int row = rank / GROUPS;
        int col = rank % GROUPS;
        return row % 2 == 0 ? col : GROUPS - 1 - col;
    }

    static Conference conferenceOfGroup(int group) {
        return Conference.values()[group / DIVISIONS_PER_CONFERENCE];
    }

    static int divisionOfGroup(int group) {
        return group % DIVISIONS_PER_CONFERENCE + 1;
    }

    /** Group order used by every grid: division first, then conference, so one row of 4 = Division n of each conference. */
    public static <T> Comparator<T> byDivisionThenConference(Function<T, Conference> conference, ToIntFunction<T> division) {
        return Comparator.comparingInt(division).thenComparing(conference);
    }

    /** Label of a group, e.g. "East - Division 1" (same text everywhere: standings, cup groups, team lists). */
    public static String groupLabel(Conference conference, int division) {
        return conference.getLabel() + " - Division " + division;
    }

    /** Teams of a season grouped as "East - Division 1", "West - Division 1", ... "South - Division 3" (division-major: one grid row of 4 = Division n of every conference), best ELO first. */
    @Transactional(readOnly = true)
    public Map<String, List<SeasonTeam>> groupedTeams(Long seasonId) {
        Map<String, List<SeasonTeam>> grouped = new LinkedHashMap<>();
        List<SeasonTeam> ordered = new ArrayList<>(seasonTeams.findBySeasonIdOrderByConferenceAscDivisionAsc(seasonId));
        ordered.sort(byDivisionThenConference(SeasonTeam::getConference, SeasonTeam::getDivision));
        for (SeasonTeam st : ordered) {
            grouped.computeIfAbsent(groupLabel(st.getConference(), st.getDivision()), k -> new ArrayList<>()).add(st);
        }
        grouped.values().forEach(list -> list.sort(
                Comparator.comparingInt((SeasonTeam s) -> s.getTeam().getElo()).reversed()
                        .thenComparing(s -> s.getTeam().getName())));
        return grouped;
    }

    /** Deletes every season of a type; games, series and cup games go with them (ON DELETE CASCADE). */
    @Transactional
    public int deleteAll(SeasonType type) {
        List<Season> all = seasons.findAllByTypeOrderBySeasonNumberDesc(type);
        seasons.deleteAll(all);
        return all.size();
    }
}
