package com.basketballsim.service;

import com.basketballsim.domain.Conference;
import com.basketballsim.domain.CupGame;
import com.basketballsim.domain.CupStatus;
import com.basketballsim.domain.GameStatus;
import com.basketballsim.domain.Referee;
import com.basketballsim.domain.Season;
import com.basketballsim.domain.SeasonStatus;
import com.basketballsim.domain.SeasonType;
import com.basketballsim.domain.SeriesStage;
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
 * the regular-season standings. Group stage = each division plays a single round-robin; knockout = 8 best-of-5 series plus a single third-place game
 * (the {@code series} table with phase CUP, best of 5). Same locking rules as the other services.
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
    private final EloRatingService elo;

    public CupService(SeasonRepository seasons, SeasonTeamRepository seasonTeams, CupGameRepository cupGames,
                      SeriesRepository seriesRepo, RefereeRepository referees, MatchService matchService,
                      PostseasonService postseason, EloRatingService elo) {
        this.seasons = seasons;
        this.seasonTeams = seasonTeams;
        this.cupGames = cupGames;
        this.seriesRepo = seriesRepo;
        this.referees = referees;
        this.matchService = matchService;
        this.postseason = postseason;
        this.elo = elo;
    }

    public record Played(int games) {
    }

    /**
     * Read model for the cup page.
     *
     * @param groups    cup standings per "East - Division 1" ... in rank order
     * @param qualified ids of the group winners that reached the knockout (empty until the group stage is over)
     * @param wildCards ids of the wild-card teams (best runner-up of each conference)
     * @param bracket   the shared court bracket (conference trees, cross-conference semifinals, Finals, third place)
     */
    public record View(Map<String, List<StandingsCalculator.Row>> groups, Set<Long> qualified, Set<Long> wildCards,
                       BracketView bracket, Team champion, Team runnerUp, Team thirdPlace, Team fourthPlace,
                       int lastRound) {
    }

    // ---------------------------------------------------------------- start

    @Transactional
    public void start(Long seasonId) {
        Season season = lock(seasonId);
        if (season.getType() != SeasonType.CUP) {
            throw new IllegalStateException("Only a cup season has a cup; league seasons have a regular season.");
        }
        if (season.getCupStatus() != CupStatus.NOT_STARTED) {
            throw new IllegalStateException("The cup has already started.");
        }
        if (!CupPlanner.isAvailable(season.getTeamCount())) {
            throw new IllegalStateException("The cup needs at least " + CupPlanner.MIN_TEAMS_PER_GROUP
                    + " teams per division, i.e. a season of " + CupPlanner.MIN_TEAMS_PER_GROUP * SeasonService.GROUPS
                    + " teams or more.");
        }
        List<Referee> pool = referees.findAllByDeletedAtIsNullOrderByNameAsc();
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
        season.setStatus(SeasonStatus.ACTIVE);
    }

    // ------------------------------------------------------------- simulate

    /** Group stage: plays the lowest unfinished round of every group. Knockout: plays the lowest unfinished round. */
    @Transactional
    public Played simulateNextRound(Long seasonId) {
        return run(seasonId, true);
    }

    /** Group stage only: plays every remaining group round and stops once the knockout bracket exists. */
    @Transactional
    public Played simulateAll(Long seasonId) {
        return run(seasonId, false);
    }

    /** Plays one ready knockout series (all its games) and advances the bracket. */
    @Transactional
    public Played playSeries(Long seasonId, Long seriesId) {
        Season season = lock(seasonId);
        if (season.getCupStatus() != CupStatus.KNOCKOUT) {
            throw new IllegalStateException("The knockout stage is not running.");
        }
        Series series = seriesRepo.findById(seriesId)
                .filter(s -> s.getSeason().getId().equals(seasonId) && s.getPhase() == SeriesPhase.CUP)
                .orElseThrow(() -> new NoSuchElementException("Series " + seriesId));
        if (series.isComplete()) {
            throw new IllegalStateException("This series is already decided.");
        }
        if (!series.isReady()) {
            throw new IllegalStateException("This series is waiting for its teams.");
        }
        List<Referee> pool = referees.findAllByDeletedAtIsNullOrderByNameAsc();
        if (pool.isEmpty()) {
            throw new IllegalStateException("Add at least one referee first.");
        }
        int games = postseason.playOut(series, season, pool);
        advanceKnockout(season, seriesRepo.findBySeasonId(seasonId));
        return new Played(games);
    }

    private Played run(Long seasonId, boolean singleRound) {
        Season season = lock(seasonId);
        if (season.getCupStatus() != CupStatus.GROUP_STAGE && season.getCupStatus() != CupStatus.KNOCKOUT) {
            throw new IllegalStateException("The cup is not running.");
        }
        if (!singleRound && season.getCupStatus() == CupStatus.KNOCKOUT) {
            throw new IllegalStateException("Simulate all only covers the group stage: play each knockout series with its Play button.");
        }
        List<Referee> pool = referees.findAllByDeletedAtIsNullOrderByNameAsc();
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
            if (season.getCupStatus() == CupStatus.KNOCKOUT) {
                break; // "simulate all" ends with the group stage; knockout series are played one by one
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
                elo.applyResult(g.getHomeTeam(), g.getAwayTeam(), g.getHomeScore(), g.getAwayScore());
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
            finish(season);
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
        advanceKnockout(season, all);
        return played;
    }

    private void advanceKnockout(Season season, List<Series> all) {
        Map<Long, Integer> rank = new HashMap<>();
        List<StandingsCalculator.Row> cupRanking = ranking(season.getId());
        for (int i = 0; i < cupRanking.size(); i++) {
            rank.put(cupRanking.get(i).teamId(), i);
        }
        if (PostseasonService.advanceBracket(all, SeriesPhase.CUP, rank)) {
            finish(season);
        }
    }

    private void finish(Season season) {
        season.setCupStatus(CupStatus.COMPLETED);
        season.setStatus(SeasonStatus.COMPLETED);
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
        List<StandingsCalculator.Row> rows = new ArrayList<>(StandingsCalculator.compute(refs, scores));
        // tie-break order: wins, point difference, points scored, ELO (then name, so the order is stable)
        Map<Long, Integer> eloOf = new HashMap<>();
        for (SeasonTeam st : seasonTeams.findBySeasonId(seasonId)) {
            eloOf.put(st.getTeam().getId(), st.getTeam().getElo());
        }
        rows.sort(StandingsCalculator.ORDER_WITHOUT_NAME
                .thenComparing(Comparator.comparingInt((StandingsCalculator.Row r) -> eloOf.getOrDefault(r.teamId(), 0)).reversed())
                .thenComparing(StandingsCalculator.Row::name));
        return rows;
    }

    @Transactional(readOnly = true)
    public View view(Long seasonId) {
        Season season = seasons.findById(seasonId).orElseThrow(() -> new NoSuchElementException("Season " + seasonId));
        List<StandingsCalculator.Row> ranking = ranking(seasonId);

        Set<Long> qualified = new HashSet<>();
        Set<Long> wildCards = new HashSet<>();
        if (season.getCupStatus() == CupStatus.KNOCKOUT || season.getCupStatus() == CupStatus.COMPLETED) {
            CupPlanner.Qualified q = CupPlanner.qualify(ranking);
            qualified.addAll(q.groupWinners());
            wildCards.addAll(q.wildCards());
        }

        List<StandingsCalculator.Row> byGroup = new ArrayList<>(ranking);
        byGroup.sort(SeasonService.byDivisionThenConference(StandingsCalculator.Row::conference, StandingsCalculator.Row::division)); // stable: rank order kept inside a group; division-major so a row of 4 = Division n of each conference
        Map<String, List<StandingsCalculator.Row>> groups = new LinkedHashMap<>();
        for (StandingsCalculator.Row r : byGroup) {
            groups.computeIfAbsent(SeasonService.groupLabel(r.conference(), r.division()), k -> new ArrayList<>()).add(r);
        }

        List<Series> knockout = seriesRepo.findBySeasonId(seasonId);
        BracketView bracket = BracketView.build(knockout, SeriesPhase.CUP, postseason.scoreText(seasonId),
                postseason.previewIds(seasonId));
        Team champion = null;
        Team runnerUp = null;
        Team third = null;
        Team fourth = null;
        for (Series s : knockout) {
            if (s.getPhase() != SeriesPhase.CUP || !s.isComplete()) {
                continue;
            }
            if (s.getStage() == SeriesStage.FINAL) {
                champion = s.getWinner();
                runnerUp = s.loser();
            } else if (s.getStage() == SeriesStage.THIRD) {
                third = s.getWinner();
                fourth = s.loser();
            }
        }
        return new View(groups, qualified, wildCards, bracket, champion, runnerUp, third, fourth, cupGames.lastRound(seasonId));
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
