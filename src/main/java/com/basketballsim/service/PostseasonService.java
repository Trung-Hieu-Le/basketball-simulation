package com.basketballsim.service;

import com.basketballsim.domain.Conference;
import com.basketballsim.domain.Referee;
import com.basketballsim.domain.Season;
import com.basketballsim.domain.SeasonStatus;
import com.basketballsim.domain.SeasonTeam;
import com.basketballsim.domain.Series;
import com.basketballsim.domain.SeriesGame;
import com.basketballsim.domain.SeriesPhase;
import com.basketballsim.domain.SeriesStage;
import com.basketballsim.domain.Team;
import com.basketballsim.repo.RefereeRepository;
import com.basketballsim.repo.SeasonRepository;
import com.basketballsim.repo.SeasonTeamRepository;
import com.basketballsim.repo.SeriesGameRepository;
import com.basketballsim.repo.SeriesRepository;
import com.basketballsim.service.PostseasonPlanner.Format;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.function.Function;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Play-In and Playoffs (see {@link PostseasonPlanner} for the format). Like the regular season, every write takes
 * the season row lock first. Series are simulated a whole round at a time: all series of the lowest unfinished
 * round are played out, then the winners are moved into the next round ({@link #advance}).
 */
@Service
public class PostseasonService {

    private final SeasonRepository seasons;
    private final SeasonTeamRepository seasonTeams;
    private final SeriesRepository seriesRepo;
    private final SeriesGameRepository seriesGames;
    private final RefereeRepository referees;
    private final RegularSeasonService regularSeason;
    private final MatchService matchService;
    private final EloRatingService elo;

    public PostseasonService(SeasonRepository seasons, SeasonTeamRepository seasonTeams, SeriesRepository seriesRepo,
                             SeriesGameRepository seriesGames, RefereeRepository referees,
                             RegularSeasonService regularSeason, MatchService matchService, EloRatingService elo) {
        this.seasons = seasons;
        this.seasonTeams = seasonTeams;
        this.seriesRepo = seriesRepo;
        this.seriesGames = seriesGames;
        this.referees = referees;
        this.regularSeason = regularSeason;
        this.matchService = matchService;
        this.elo = elo;
    }

    /** How many series and games a simulate call played. */
    public record Played(int series, int games) {
    }

    /** Read model for the postseason page: Play-In blocks (by conference) and the shared court bracket. */
    public record View(Format format, Map<String, List<BracketView.Card>> playIn, BracketView bracket, Team champion,
                       Team runnerUp, Team thirdPlace, Team fourthPlace) {
    }

    // ---------------------------------------------------------------- start

    @Transactional
    public void start(Long seasonId) {
        Season season = lock(seasonId);
        if (season.getStatus() != SeasonStatus.REGULAR_COMPLETE) {
            throw new IllegalStateException("The regular season must be completed before the postseason can start.");
        }
        Map<Conference, List<Team>> ranked = rankedTeamsByConference(seasonId);
        Format format = PostseasonPlanner.formatFor(ranked.get(Conference.EAST).size());
        if (season.getType() != com.basketballsim.domain.SeasonType.LEAGUE) {
            throw new IllegalStateException("Only a league season has a postseason.");
        }
        if (format.playIn()) {
            for (Conference conference : Conference.values()) {
                createPlayIn(season, conference, ranked.get(conference));
            }
            season.setStatus(SeasonStatus.PLAY_IN);
        } else {
            Map<Conference, List<Team>> seeds = new EnumMap<>(Conference.class);
            for (Conference conference : Conference.values()) {
                seeds.put(conference, ranked.get(conference).subList(0, format.playoffTeams()));
            }
            createPlayoffs(season, format, seeds);
            season.setStatus(SeasonStatus.PLAYOFFS);
        }
    }

    /** Teams of each conference in regular-season order, best first (index 0 = seed 1). */
    private Map<Conference, List<Team>> rankedTeamsByConference(Long seasonId) {
        Map<Long, Team> teamById = new HashMap<>();
        for (SeasonTeam st : seasonTeams.findBySeasonIdOrderByConferenceAscDivisionAsc(seasonId)) {
            teamById.put(st.getTeam().getId(), st.getTeam());
        }
        Map<Conference, List<Team>> ranked = new EnumMap<>(Conference.class);
        for (Conference conference : Conference.values()) {
            ranked.put(conference, new ArrayList<>());
        }
        for (StandingsCalculator.Row row : regularSeason.ranking(seasonId)) {
            ranked.get(row.conference()).add(teamById.get(row.teamId()));
        }
        return ranked;
    }

    /** 7v8 and 9v10 (single games, higher seed hosts), then loser of 7v8 against winner of 9v10 for the 8th seed. */
    private void createPlayIn(Season season, Conference conference, List<Team> ranked) {
        int first = PostseasonPlanner.PLAY_IN_FIRST_SEED; // 7
        Series seventhEighth = new Series(season, SeriesPhase.PLAY_IN, conference, 1, 1, PostseasonPlanner.PLAY_IN_BEST_OF);
        seventhEighth.setTeamA(ranked.get(first - 1), first);
        seventhEighth.setTeamB(ranked.get(first), first + 1);
        seventhEighth.setHomeCourtTeam(ranked.get(first - 1));

        Series ninthTenth = new Series(season, SeriesPhase.PLAY_IN, conference, 1, 2, PostseasonPlanner.PLAY_IN_BEST_OF);
        ninthTenth.setTeamA(ranked.get(first + 1), first + 2);
        ninthTenth.setTeamB(ranked.get(first + 2), first + 3);
        ninthTenth.setHomeCourtTeam(ranked.get(first + 1));

        Series eighthSeed = new Series(season, SeriesPhase.PLAY_IN, conference, 2, 1, PostseasonPlanner.PLAY_IN_BEST_OF);
        seriesRepo.saveAll(List.of(seventhEighth, ninthTenth, eighthSeed));
    }

    private void createPlayoffs(Season season, Format format, Map<Conference, List<Team>> seeds) {
        createBracket(season, SeriesPhase.PLAYOFFS, PostseasonPlanner.PLAYOFF_BEST_OF, format.playoffTeams(), seeds);
    }

    /**
     * Creates every series of a fixed bracket up front (playoffs, or the NBA Cup knockout); only round 1 has teams,
     * later rounds are filled by {@link #advanceBracket}.
     *
     * @param field seeds per conference (a power of two); seeds.get(conference).get(0) is seed 1
     */
    public void createBracket(Season season, SeriesPhase phase, int bestOf, int field, Map<Conference, List<Team>> seeds) {
        seriesRepo.saveAll(buildBracket(season, phase, bestOf, field, seeds));
    }

    /** The series of a whole bracket (not saved): see {@link #createBracket}. Pure, so it can be tested without a database. */
    static List<Series> buildBracket(Season season, SeriesPhase phase, int bestOf, int field,
                                     Map<Conference, List<Team>> seeds) {
        int rounds = Integer.numberOfTrailingZeros(field);
        List<Integer> order = PostseasonPlanner.seedOrder(field);
        int semiRound = rounds + 1;
        List<Series> created = new ArrayList<>();
        for (Conference conference : Conference.values()) {
            List<Team> teams = seeds.get(conference);
            for (int round = 1; round <= rounds; round++) {
                for (int slot = 1; slot <= field >> round; slot++) {
                    Series series = new Series(season, phase, conference, round, slot, bestOf);
                    if (round == 1) {
                        int seedA = order.get(2 * (slot - 1));
                        int seedB = order.get(2 * (slot - 1) + 1);
                        series.setTeamA(teams.get(seedA - 1), seedA);
                        series.setTeamB(teams.get(seedB - 1), seedB);
                        series.setHomeCourtTeam(teams.get(Math.min(seedA, seedB) - 1));
                    }
                    created.add(series);
                }
            }
        }
        // cross-conference stage: two semifinals (EAST v WEST, NORTH v SOUTH), the Finals and the third-place game
        for (int slot = 1; slot <= Conference.values().length / 2; slot++) {
            created.add(new Series(season, phase, null, SeriesStage.SEMI, semiRound, slot, bestOf));
        }
        created.add(new Series(season, phase, null, SeriesStage.FINAL, semiRound + 1, PostseasonPlanner.FINAL_SLOT, bestOf));
        created.add(new Series(season, phase, null, SeriesStage.THIRD, semiRound + 1,
                PostseasonPlanner.THIRD_PLACE_SLOT, PostseasonPlanner.THIRD_PLACE_BEST_OF));
        return created;
    }

    // ------------------------------------------------------------- simulate

    /** Plays every series of the lowest unfinished round, then advances the winners. */
    @Transactional
    public Played simulateNextRound(Long seasonId) {
        return run(seasonId, true);
    }

    /**
     * Plays one ready Play-In / Playoffs series (all its games) and advances the winners. There is no "simulate all":
     * every knockout series is played on its own.
     */
    @Transactional
    public Played playSeries(Long seasonId, Long seriesId) {
        Season season = lock(seasonId);
        if (season.getType() != com.basketballsim.domain.SeasonType.LEAGUE
                || (season.getStatus() != SeasonStatus.PLAY_IN && season.getStatus() != SeasonStatus.PLAYOFFS)) {
            throw new IllegalStateException("The postseason is not running.");
        }
        Series series = seriesRepo.findById(seriesId)
                .filter(s -> s.getSeason().getId().equals(seasonId) && s.getPhase() != SeriesPhase.CUP && s.getPhase() != SeriesPhase.REGION)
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
        int games = playOut(series, season, pool);
        advance(season);
        return new Played(1, games);
    }

    private Played run(Long seasonId, boolean singleRound) {
        Season season = lock(seasonId);
        if (season.getType() != com.basketballsim.domain.SeasonType.LEAGUE) {
            throw new IllegalStateException("Only a league season has a postseason.");
        }
        if (season.getStatus() != SeasonStatus.PLAY_IN && season.getStatus() != SeasonStatus.PLAYOFFS) {
            throw new IllegalStateException("The postseason is not running.");
        }
        List<Referee> pool = referees.findAllByDeletedAtIsNullOrderByNameAsc();
        if (pool.isEmpty()) {
            throw new IllegalStateException("Add at least one referee first.");
        }

        int seriesPlayed = 0;
        int gamesPlayed = 0;
        while (season.getStatus() == SeasonStatus.PLAY_IN || season.getStatus() == SeasonStatus.PLAYOFFS) {
            List<Series> open = seriesRepo.findBySeasonId(seasonId).stream()
                    .filter(s -> s.getPhase() != SeriesPhase.CUP && !s.isComplete())
                    .sorted(Comparator.comparing((Series s) -> s.getPhase().ordinal()).thenComparingInt(Series::getRoundNo))
                    .toList();
            if (open.isEmpty()) {
                break;
            }
            Series first = open.get(0);
            for (Series s : open) {
                if (s.getPhase() != first.getPhase() || s.getRoundNo() != first.getRoundNo()) {
                    continue;
                }
                if (!s.isReady()) {
                    throw new IllegalStateException("Series " + s.getId() + " is waiting for its teams.");
                }
                gamesPlayed += playOut(s, season, pool);
                seriesPlayed++;
            }
            advance(season);
            if (singleRound) {
                break;
            }
        }
        return new Played(seriesPlayed, gamesPlayed);
    }

    /** Plays a ready series game by game until someone wins it; also used for the NBA Cup knockout. */
    public int playOut(Series series, Season season, List<Referee> pool) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int played = 0;
        if (series.getHomeCourtTeam() == null) {
            throw new IllegalStateException("Series " + series.getId() + " has no home-court team.");
        }
        while (!series.isComplete()) {
            int gameNo = series.nextGameNumber();
            Team home = series.hostOfGame(gameNo);
            Team away = series.opponentOf(home);
            Referee referee = pool.get(random.nextInt(pool.size())); // independent of the teams
            SeriesGame game = new SeriesGame(series, gameNo, home, away, referee, random.nextLong());
            MatchService.Played result = matchService.simulate(home, away, referee.getId(), game.getSeed(), season.getMeta());
            game.markPlayed(result.result().getHomeScore(), result.result().getAwayScore(), result.result().getOvertimes());
            elo.applyResult(home, away, game.getHomeScore(), game.getAwayScore());
            seriesGames.save(game);
            series.recordWin(game.winnerTeam());
            played++;
        }
        return played;
    }

    // -------------------------------------------------------------- advance

    /** Moves finished series' winners (and Play-In losers) into the series they feed; idempotent. */
    private void advance(Season season) {
        List<Series> all = seriesRepo.findBySeasonId(season.getId());
        if (season.getStatus() == SeasonStatus.PLAY_IN) {
            advancePlayIn(season, all);
        }
        if (season.getStatus() == SeasonStatus.PLAYOFFS) {
            advancePlayoffs(season, seriesRepo.findBySeasonId(season.getId()));
        }
    }

    private void advancePlayIn(Season season, List<Series> all) {
        boolean allDone = true;
        for (Conference conference : Conference.values()) {
            Series seventhEighth = find(all, SeriesPhase.PLAY_IN, conference, 1, 1);
            Series ninthTenth = find(all, SeriesPhase.PLAY_IN, conference, 1, 2);
            Series eighthSeed = find(all, SeriesPhase.PLAY_IN, conference, 2, 1);
            if (seventhEighth.isComplete() && ninthTenth.isComplete() && eighthSeed.getTeamA() == null) {
                Team loser = seventhEighth.loser();
                Team winner = ninthTenth.getWinner();
                eighthSeed.setTeamA(loser, seventhEighth.seedOf(loser));
                eighthSeed.setTeamB(winner, ninthTenth.seedOf(winner));
                eighthSeed.setHomeCourtTeam(loser); // seed 7 or 8 always ranks above seed 9 or 10
            }
            allDone &= eighthSeed.isComplete();
        }
        if (!allDone) {
            return;
        }
        Map<Conference, List<Team>> ranked = rankedTeamsByConference(season.getId());
        Map<Conference, List<Team>> seeds = new EnumMap<>(Conference.class);
        for (Conference conference : Conference.values()) {
            List<Team> field = new ArrayList<>(ranked.get(conference).subList(0, PostseasonPlanner.PLAY_IN_FIRST_SEED - 1));
            field.add(find(all, SeriesPhase.PLAY_IN, conference, 1, 1).getWinner()); // seed 7
            field.add(find(all, SeriesPhase.PLAY_IN, conference, 2, 1).getWinner()); // seed 8
            seeds.put(conference, field);
        }
        createPlayoffs(season, new Format(PostseasonPlanner.MAX_PLAYOFF_TEAMS, true), seeds);
        season.setStatus(SeasonStatus.PLAYOFFS);
    }

    private void advancePlayoffs(Season season, List<Series> all) {
        Map<Long, Integer> regularRank = new HashMap<>();
        List<StandingsCalculator.Row> ranking = regularSeason.ranking(season.getId());
        for (int i = 0; i < ranking.size(); i++) {
            regularRank.put(ranking.get(i).teamId(), i);
        }
        if (advanceBracket(all, SeriesPhase.PLAYOFFS, regularRank)) {
            season.setStatus(SeasonStatus.COMPLETED);
        }
    }

    /**
     * Moves the winners of finished series of {@code phase} into the series they feed, and the semifinal losers into
     * the third-place game (idempotent).
     *
     * @param rank team id -> position in the ranking that decides home court across conferences
     * @return whether the whole bracket (Finals and third-place game) is finished
     */
    static boolean advanceBracket(List<Series> all, SeriesPhase phase, Map<Long, Integer> rank) {
        Series finals = stageSeries(all, phase, SeriesStage.FINAL);
        Series third = stageSeries(all, phase, SeriesStage.THIRD);
        int conferenceRounds = all.stream()
                .filter(s -> s.getPhase() == phase && s.getStage() == SeriesStage.CONFERENCE)
                .mapToInt(Series::getRoundNo).max().orElse(0);

        for (Series series : all) {
            if (series.getPhase() != phase || !series.isComplete()) {
                continue;
            }
            if (series.getStage() == SeriesStage.CONFERENCE) {
                if (series.getRoundNo() == conferenceRounds) {
                    Series semi = find(all, phase, null, conferenceRounds + 1, PostseasonPlanner.semiSlot(series.getConference()));
                    place(semi, series, series.getWinner(), PostseasonPlanner.semiFeedsSlotA(series.getConference()), rank);
                } else {
                    Series next = find(all, phase, series.getConference(),
                            series.getRoundNo() + 1, PostseasonPlanner.nextSlot(series.getSlot()));
                    place(next, series, series.getWinner(), PostseasonPlanner.feedsSlotA(series.getSlot()), rank);
                }
            } else if (series.getStage() == SeriesStage.SEMI) {
                boolean slotA = series.getSlot() == 1;
                place(finals, series, series.getWinner(), slotA, rank);
                place(third, series, series.loser(), slotA, rank);
            }
        }
        return finals.isComplete() && third.isComplete();
    }

    private static Series stageSeries(List<Series> all, SeriesPhase phase, SeriesStage stage) {
        return all.stream().filter(s -> s.getPhase() == phase && s.getStage() == stage).findFirst()
                .orElseThrow(() -> new IllegalStateException("The " + stage + " series is missing."));
    }

    /** Puts {@code team} (a winner, or a semifinal loser) into slot A or B of {@code target} if still empty; fixes home court. */
    private static void place(Series target, Series from, Team team, boolean slotA, Map<Long, Integer> regularRank) {
        int seed = from.seedOf(team);
        if (slotA && target.getTeamA() == null) {
            target.setTeamA(team, seed);
        } else if (!slotA && target.getTeamB() == null) {
            target.setTeamB(team, seed);
        }
        if (target.isReady() && target.getHomeCourtTeam() == null) {
            target.setHomeCourtTeam(betterTeam(target, regularRank));
        }
    }

    /**
     * Home court. Inside a conference the better seed has it. In the cross-conference stages the two seeds come from
     * different conferences and are not comparable, so the better record (rank index, 0 = best) decides.
     *
     * @param regularRank team id -> position in the whole-league ranking
     */
    static Team betterTeam(Series series, Map<Long, Integer> regularRank) {
        boolean crossConference = series.getConference() == null;
        if (!crossConference && series.getSeedA() < series.getSeedB()) {
            return series.getTeamA();
        }
        if (!crossConference && series.getSeedA() > series.getSeedB()) {
            return series.getTeamB();
        }
        return regularRank.get(series.getTeamA().getId()) <= regularRank.get(series.getTeamB().getId())
                ? series.getTeamA() : series.getTeamB();
    }

    static Series find(List<Series> all, SeriesPhase phase, Conference conference, int round, int slot) {
        return all.stream()
                .filter(s -> s.getPhase() == phase && Objects.equals(s.getConference(), conference)
                        && s.getRoundNo() == round && s.getSlot() == slot)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Missing series " + phase + " " + conference + " round " + round + " slot " + slot));
    }

    // ----------------------------------------------------------------- view

    @Transactional(readOnly = true)
    public View view(Long seasonId) {
        Season season = seasons.findById(seasonId).orElseThrow(() -> new NoSuchElementException("Season " + seasonId));
        Format format = PostseasonPlanner.formatFor(SeasonService.teamsPerConference(season.getTeamCount()));

        List<Series> all = new ArrayList<>(seriesRepo.findBySeasonId(seasonId));
        all.sort(Comparator.comparingInt((Series s) -> s.getRoundNo())
                .thenComparingInt(s -> s.getConference() == null ? 99 : s.getConference().ordinal())
                .thenComparingInt(Series::getSlot));

        Map<String, List<BracketView.Card>> playIn = new LinkedHashMap<>();
        Function<Series, String> scoreOf = scoreText(seasonId);
        Function<Series, Long> previewOf = previewIds(seasonId);
        for (Series s : all) {
            if (s.getPhase() == SeriesPhase.PLAY_IN) {
                String label = s.getRoundNo() == 1 ? (s.getSlot() == 1 ? "7 v 8" : "9 v 10") : "For the 8th seed";
                playIn.computeIfAbsent(s.getConference().getLabel() + " – Play-In", k -> new ArrayList<>())
                        .add(BracketView.card(s, label, scoreOf, previewOf));
            }
        }
        BracketView bracket = BracketView.build(all, SeriesPhase.PLAYOFFS, scoreOf, previewOf);
        Team champion = null;
        Team runnerUp = null;
        Team third = null;
        Team fourth = null;
        for (Series s : all) {
            if (s.getPhase() != SeriesPhase.PLAYOFFS || !s.isComplete()) {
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
        return new View(format, playIn, bracket, champion, runnerUp, third, fourth);
    }

    /** Id of the single played game of a best-of-1 series (what a card's hover preview shows), else null. */
    Function<Series, Long> previewIds(Long seasonId) {
        Map<Long, Long> single = new HashMap<>();
        for (SeriesGame g : seriesGames.findBySeriesSeasonIdOrderBySeriesIdAscGameNoAsc(seasonId)) {
            if (g.getSeries().getBestOf() == 1 && g.isPlayed()) {
                single.put(g.getSeries().getId(), g.getId());
            }
        }
        return series -> series.getBestOf() == 1 ? single.get(series.getId()) : null;
    }

    /** Series score "4–2" for a best-of series; the final score "98–91" (home first) for a single game. */
    Function<Series, String> scoreText(Long seasonId) {
        Map<Long, SeriesGame> single = new HashMap<>();
        for (SeriesGame g : seriesGames.findBySeriesSeasonIdOrderBySeriesIdAscGameNoAsc(seasonId)) {
            if (g.getSeries().getBestOf() == 1 && g.isPlayed()) {
                single.put(g.getSeries().getId(), g);
            }
        }
        return series -> {
            if (series.getBestOf() == 1) {
                SeriesGame g = single.get(series.getId());
                if (g == null) {
                    return "";
                }
                return g.getHomeTeam().getId().equals(series.getTeamA().getId())
                        ? g.getHomeScore() + "–" + g.getAwayScore()
                        : g.getAwayScore() + "–" + g.getHomeScore(); // always from slot A's side, like the card
            }
            return series.getWinsA() + series.getWinsB() == 0 ? "" : series.getScoreText();
        };
    }

    private Season lock(Long seasonId) {
        return seasons.lockById(seasonId).orElseThrow(() -> new NoSuchElementException("Season " + seasonId));
    }
}
