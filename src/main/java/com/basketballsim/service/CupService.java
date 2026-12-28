package com.basketballsim.service;

import com.basketballsim.domain.Conference;
import com.basketballsim.domain.CupGame;
import com.basketballsim.domain.CupStatus;
import com.basketballsim.domain.GameStatus;
import com.basketballsim.domain.Referee;
import com.basketballsim.domain.Season;
import com.basketballsim.domain.SeasonStatus;
import com.basketballsim.domain.SeasonTeam;
import com.basketballsim.domain.Series;
import com.basketballsim.domain.SeriesPhase;
import com.basketballsim.domain.Team;
import com.basketballsim.repo.CupGameRepository;
import com.basketballsim.repo.RefereeRepository;
import com.basketballsim.repo.SeasonRepository;
import com.basketballsim.repo.SeasonTeamRepository;
import com.basketballsim.repo.SeriesRepository;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * NBA Cup (see {@link CupPlanner}). Independent of the regular season and the postseason: its games never count in
 * the regular-season standings. Group stage = each division plays a single round-robin; knockout = 8 single games
 * (the {@code series} table with phase CUP and best of 1). Same locking rules as the other services.
 */
@Service
public class CupService {

    private final SeasonRepository seasons;
    private final SeasonTeamRepository seasonTeams;
    private final CupGameRepository cupGames;
    private final SeriesRepository seriesRepo;
    private final RefereeRepository referees;
    private final MatchService matchService;
    private final PostseasonService postseason;

    public CupService(SeasonRepository seasons, SeasonTeamRepository seasonTeams, CupGameRepository cupGames,
                      SeriesRepository seriesRepo, RefereeRepository referees, MatchService matchService,
                      PostseasonService postseason) {
        this.seasons = seasons;
        this.seasonTeams = seasonTeams;
        this.cupGames = cupGames;
        this.seriesRepo = seriesRepo;
        this.referees = referees;
        this.matchService = matchService;
        this.postseason = postseason;
    }

    public record Played(int games) {
    }

    /**
     * Read model for the cup page.
     *
     * @param groups    cup standings per "East - Division 1" ... in rank order
     * @param qualified ids of the knockout teams (empty until the group stage is over)
     * @param bracket   knockout series by label ("East – Quarterfinals" ... "Final")
     */
    public record View(Map<String, List<StandingsCalculator.Row>> groups, Set<Long> qualified,
                       Map<String, List<Series>> bracket, Team champion, int lastRound) {
    }

    // ---------------------------------------------------------------- start

    @Transactional
    public void start(Long seasonId) {
        Season season = lock(seasonId);
        if (season.getStatus() == SeasonStatus.SETUP) {
            throw new IllegalStateException("Generate the season's schedule before starting the cup.");
        }
        if (season.getCupStatus() != CupStatus.NOT_STARTED) {
            throw new IllegalStateException("The cup has already started.");
        }
        if (!CupPlanner.isAvailable(season.getTeamCount())) {
            throw new IllegalStateException("The cup needs at least " + CupPlanner.MIN_TEAMS_PER_GROUP
                    + " teams per division, i.e. a season of " + CupPlanner.MIN_TEAMS_PER_GROUP * SeasonService.GROUPS
                    + " teams or more.");
        }
        List<Referee> pool = referees.findAllByOrderByNameAsc();
        if (pool.isEmpty()) {
            throw new IllegalStateException("Add at least one referee first.");
        }

        Map<String, List<SeasonTeam>> byGroup = new LinkedHashMap<>();
        for (SeasonTeam st : seasonTeams.findBySeasonIdOrderByConferenceAscDivisionAsc(seasonId)) {
            byGroup.computeIfAbsent(st.getConference() + "/" + st.getDivision(), k -> new ArrayList<>()).add(st);
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<CupGame> created = new ArrayList<>();
        for (List<SeasonTeam> group : byGroup.values()) {
            List<Team> teams = new ArrayList<>();
            for (SeasonTeam st : group) {
                teams.add(st.getTeam());
            }
            Collections.shuffle(teams, random); // only decides who gets the extra home game; balance holds for any order
            Conference conference = group.get(0).getConference();
            int division = group.get(0).getDivision();
            for (ScheduleGenerator.Pairing p : ScheduleGenerator.singleRoundRobin(teams.size())) {
                Referee referee = pool.get(random.nextInt(pool.size())); // independent of the teams
                created.add(new CupGame(season, conference, division, p.round(),
                        teams.get(p.home()), teams.get(p.away()), referee, random.nextLong()));
            }
        }
        cupGames.saveAll(created);
        season.setCupStatus(CupStatus.GROUP_STAGE);
    }

    // ------------------------------------------------------------- simulate

    /** Group stage: plays the lowest unfinished round of every group. Knockout: plays the lowest unfinished round. */
    @Transactional
    public Played simulateNextRound(Long seasonId) {
        return run(seasonId, true);
    }

    @Transactional
    public Played simulateAll(Long seasonId) {
        return run(seasonId, false);
    }

    private Played run(Long seasonId, boolean singleRound) {
        Season season = lock(seasonId);
        if (season.getCupStatus() != CupStatus.GROUP_STAGE && season.getCupStatus() != CupStatus.KNOCKOUT) {
            throw new IllegalStateException("The cup is not running.");
        }
        List<Referee> pool = referees.findAllByOrderByNameAsc();
        if (pool.isEmpty()) {
            throw new IllegalStateException("Add at least one referee first.");
        }

        int played = 0;
        while (season.getCupStatus() == CupStatus.GROUP_STAGE || season.getCupStatus() == CupStatus.KNOCKOUT) {
            if (season.getCupStatus() == CupStatus.GROUP_STAGE) {
                played += playGroupRound(season);
            } else {
                played += playKnockoutRound(season, pool);
            }
            if (singleRound) {
                break;
            }
        }
        return new Played(played);
    }

    private int playGroupRound(Season season) {
        Long seasonId = season.getId();
        int round = cupGames.firstOpenRound(seasonId);
        int played = 0;
        if (round > 0) {
            for (CupGame g : cupGames.findBySeasonIdAndRoundNoOrderByConferenceAscDivisionAscIdAsc(seasonId, round)) {
                if (g.isPlayed()) {
                    continue;
                }
                MatchService.Played result = matchService.simulate(
                        g.getHomeTeam(), g.getAwayTeam(), g.getReferee().getId(), g.getSeed(), season.getMeta());
                g.markPlayed(result.result().getHomeScore(), result.result().getAwayScore(), result.result().getOvertimes());
                played++;
            }
        }
        // the count query flushes the games just marked as played first
        if (cupGames.countBySeasonIdAndStatus(seasonId, GameStatus.SCHEDULED) == 0) {
            buildKnockout(season);
        }
        return played;
    }

    private void buildKnockout(Season season) {
        Map<Long, Team> teamById = teamsById(season.getId());
        Map<Conference, List<Long>> qualified = CupPlanner.qualifiers(ranking(season.getId()));
        Map<Conference, List<Team>> seeds = new EnumMap<>(Conference.class);
        for (Conference conference : Conference.values()) {
            List<Team> teams = new ArrayList<>();
            for (Long id : qualified.get(conference)) {
                teams.add(teamById.get(id));
            }
            seeds.put(conference, teams);
        }
        postseason.createBracket(season, SeriesPhase.CUP, CupPlanner.KNOCKOUT_BEST_OF,
                CupPlanner.KNOCKOUT_TEAMS_PER_CONFERENCE, seeds);
        season.setCupStatus(CupStatus.KNOCKOUT);
    }

    private int playKnockoutRound(Season season, List<Referee> pool) {
        List<Series> all = seriesRepo.findBySeasonId(season.getId());
        List<Series> open = all.stream()
                .filter(s -> s.getPhase() == SeriesPhase.CUP && !s.isComplete())
                .sorted(Comparator.comparingInt(Series::getRoundNo))
                .toList();
        if (open.isEmpty()) {
            season.setCupStatus(CupStatus.COMPLETED);
            return 0;
        }
        int round = open.get(0).getRoundNo();
        int played = 0;
        for (Series s : open) {
            if (s.getRoundNo() != round) {
                continue;
            }
            if (!s.isReady()) {
                throw new IllegalStateException("Cup series " + s.getId() + " is waiting for its teams.");
            }
            played += postseason.playOut(s, season, pool);
        }
        Map<Long, Integer> rank = new HashMap<>();
        List<StandingsCalculator.Row> cupRanking = ranking(season.getId());
        for (int i = 0; i < cupRanking.size(); i++) {
            rank.put(cupRanking.get(i).teamId(), i);
        }
        if (PostseasonService.advanceBracket(all, SeriesPhase.CUP, rank)) {
            season.setCupStatus(CupStatus.COMPLETED);
        }
        return played;
    }

    // ----------------------------------------------------------------- view

    /** Every team of the season by cup group-stage record (wins, point difference, points scored, name). */
    @Transactional(readOnly = true)
    public List<StandingsCalculator.Row> ranking(Long seasonId) {
        List<StandingsCalculator.TeamRef> refs = new ArrayList<>();
        for (SeasonTeam st : seasonTeams.findBySeasonIdOrderByConferenceAscDivisionAsc(seasonId)) {
            refs.add(new StandingsCalculator.TeamRef(
                    st.getTeam().getId(), st.getTeam().getName(), st.getConference(), st.getDivision()));
        }
        List<StandingsCalculator.GameScore> scores = new ArrayList<>();
        for (CupGame g : cupGames.findBySeasonIdAndStatus(seasonId, GameStatus.PLAYED)) {
            scores.add(new StandingsCalculator.GameScore(
                    g.getHomeTeam().getId(), g.getAwayTeam().getId(), g.getHomeScore(), g.getAwayScore()));
        }
        return StandingsCalculator.compute(refs, scores);
    }

    @Transactional(readOnly = true)
    public View view(Long seasonId) {
        Season season = seasons.findById(seasonId).orElseThrow(() -> new NoSuchElementException("Season " + seasonId));
        List<StandingsCalculator.Row> ranking = ranking(seasonId);

        Set<Long> qualified = new HashSet<>();
        if (season.getCupStatus() == CupStatus.KNOCKOUT || season.getCupStatus() == CupStatus.COMPLETED) {
            CupPlanner.qualifiers(ranking).values().forEach(qualified::addAll);
        }

        List<StandingsCalculator.Row> byGroup = new ArrayList<>(ranking);
        byGroup.sort(Comparator.comparing(StandingsCalculator.Row::conference)
                .thenComparingInt(StandingsCalculator.Row::division)); // stable: rank order kept inside a group
        Map<String, List<StandingsCalculator.Row>> groups = new LinkedHashMap<>();
        for (StandingsCalculator.Row r : byGroup) {
            groups.computeIfAbsent(r.conference().getLabel() + " - Division " + r.division(), k -> new ArrayList<>()).add(r);
        }

        List<Series> knockout = new ArrayList<>();
        for (Series s : seriesRepo.findBySeasonId(seasonId)) {
            if (s.getPhase() == SeriesPhase.CUP) {
                knockout.add(s);
            }
        }
        knockout.sort(Comparator.comparingInt((Series s) -> s.getRoundNo())
                .thenComparingInt(s -> s.getConference() == null ? 99 : s.getConference().ordinal())
                .thenComparingInt(Series::getSlot));
        Map<String, List<Series>> bracket = new LinkedHashMap<>();
        Team champion = null;
        for (Series s : knockout) {
            if (s.getConference() == null) {
                bracket.computeIfAbsent("Final", k -> new ArrayList<>()).add(s);
                champion = s.getWinner();
            } else {
                bracket.computeIfAbsent(s.getConference().getLabel() + " – " + knockoutRoundName(s.getRoundNo()),
                        k -> new ArrayList<>()).add(s);
            }
        }
        return new View(groups, qualified, bracket, champion, cupGames.lastRound(seasonId));
    }

    static String knockoutRoundName(int round) {
        return round == 1 ? "Quarterfinals" : "Semifinals";
    }

    private Map<Long, Team> teamsById(Long seasonId) {
        Map<Long, Team> map = new HashMap<>();
        for (SeasonTeam st : seasonTeams.findBySeasonIdOrderByConferenceAscDivisionAsc(seasonId)) {
            map.put(st.getTeam().getId(), st.getTeam());
        }
        return map;
    }

    private Season lock(Long seasonId) {
        return seasons.lockById(seasonId).orElseThrow(() -> new NoSuchElementException("Season " + seasonId));
    }
}
