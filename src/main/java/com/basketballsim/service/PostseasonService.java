package com.basketballsim.service;

import com.basketballsim.domain.Conference;
import com.basketballsim.domain.Referee;
import com.basketballsim.domain.Season;
import com.basketballsim.domain.SeasonStatus;
import com.basketballsim.domain.SeasonTeam;
import com.basketballsim.domain.Series;
import com.basketballsim.domain.SeriesGame;
import com.basketballsim.domain.SeriesPhase;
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

    public PostseasonService(SeasonRepository seasons, SeasonTeamRepository seasonTeams, SeriesRepository seriesRepo,
                             SeriesGameRepository seriesGames, RefereeRepository referees,
                             RegularSeasonService regularSeason, MatchService matchService) {
        this.seasons = seasons;
        this.seasonTeams = seasonTeams;
        this.seriesRepo = seriesRepo;
        this.seriesGames = seriesGames;
        this.referees = referees;
        this.regularSeason = regularSeason;
        this.matchService = matchService;
    }

    /** How many series and games a simulate call played. */
    public record Played(int series, int games) {
    }

    /** Read model for the postseason page. {@code rounds} keys are labels such as "East – Conference Finals". */
    public record View(Format format, Map<String, List<Series>> playIn, Map<String, List<Series>> rounds,
                       Team champion) {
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
        int rounds = Integer.numberOfTrailingZeros(field);
        List<Integer> order = PostseasonPlanner.seedOrder(field);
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
        created.add(new Series(season, phase, null, rounds + 1, 1, bestOf));
        seriesRepo.saveAll(created);
    }

    // ------------------------------------------------------------- simulate

    /** Plays every series of the lowest unfinished round, then advances the winners. */
    @Transactional
    public Played simulateNextRound(Long seasonId) {
        return run(seasonId, true);
    }

    /** Plays the rest of the postseason, up to the champion. */
    @Transactional
    public Played simulateAll(Long seasonId) {
        return run(seasonId, false);
    }

    private Played run(Long seasonId, boolean singleRound) {
        Season season = lock(seasonId);
        if (season.getStatus() != SeasonStatus.PLAY_IN && season.getStatus() != SeasonStatus.PLAYOFFS) {
            throw new IllegalStateException("The postseason is not running.");
        }
        List<Referee> pool = referees.findAllByOrderByNameAsc();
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
     * Moves the winners of finished series of {@code phase} into the series they feed (idempotent).
     *
     * @param rank team id -> position in the ranking that decides home court in the Finals
     * @return whether the Finals of this bracket is finished
     */
    static boolean advanceBracket(List<Series> all, SeriesPhase phase, Map<Long, Integer> rank) {
        Series finals = all.stream()
                .filter(s -> s.getPhase() == phase && s.getConference() == null)
                .findFirst().orElseThrow(() -> new IllegalStateException("The Finals series is missing."));

        for (Series series : all) {
            if (series.getPhase() != phase || series.getConference() == null || !series.isComplete()) {
                continue;
            }
            boolean conferenceFinal = series.getRoundNo() == finals.getRoundNo() - 1;
            if (conferenceFinal) {
                place(finals, series, series.getConference() == Conference.EAST, rank);
            } else {
                Series next = find(all, phase, series.getConference(),
                        series.getRoundNo() + 1, PostseasonPlanner.nextSlot(series.getSlot()));
                place(next, series, PostseasonPlanner.feedsSlotA(series.getSlot()), rank);
            }
        }
        return finals.isComplete();
    }

    /** Puts the winner of {@code from} into slot A or B of {@code target} (if still empty) and fixes home court. */
    private static void place(Series target, Series from, boolean slotA, Map<Long, Integer> regularRank) {
        Team winner = from.getWinner();
        int seed = from.seedOf(winner);
        if (slotA && target.getTeamA() == null) {
            target.setTeamA(winner, seed);
        } else if (!slotA && target.getTeamB() == null) {
            target.setTeamB(winner, seed);
        }
        if (target.isReady() && target.getHomeCourtTeam() == null) {
            target.setHomeCourtTeam(betterTeam(target, regularRank));
        }
    }

    /**
     * Home court. Inside a conference the better seed has it. In the Finals the two seeds come from different
     * conferences and are not comparable, so the better regular-season record (rank index, 0 = best) decides.
     *
     * @param regularRank team id -> position in the whole-league regular-season ranking
     */
    static Team betterTeam(Series series, Map<Long, Integer> regularRank) {
        boolean finals = series.getConference() == null;
        if (!finals && series.getSeedA() < series.getSeedB()) {
            return series.getTeamA();
        }
        if (!finals && series.getSeedA() > series.getSeedB()) {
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
        Format format = PostseasonPlanner.formatFor(season.getTeamCount() / SeasonService.CONFERENCES);

        List<Series> all = new ArrayList<>(seriesRepo.findBySeasonId(seasonId));
        all.sort(Comparator.comparingInt((Series s) -> s.getRoundNo())
                .thenComparingInt(s -> s.getConference() == null ? 99 : s.getConference().ordinal())
                .thenComparingInt(Series::getSlot));

        Map<String, List<Series>> playIn = new LinkedHashMap<>();
        Map<String, List<Series>> rounds = new LinkedHashMap<>();
        Team champion = null;
        int conferenceRounds = format.conferenceRounds();
        for (Series s : all) {
            if (s.getPhase() == SeriesPhase.CUP) {
                continue; // the NBA Cup has its own page
            }
            if (s.getPhase() == SeriesPhase.PLAY_IN) {
                playIn.computeIfAbsent(s.getConference().getLabel() + " – Play-In", k -> new ArrayList<>()).add(s);
            } else if (s.getConference() == null) {
                rounds.computeIfAbsent("Finals", k -> new ArrayList<>()).add(s);
                champion = s.getWinner();
            } else {
                rounds.computeIfAbsent(s.getConference().getLabel() + " – " + roundName(s.getRoundNo(), conferenceRounds),
                        k -> new ArrayList<>()).add(s);
            }
        }
        return new View(format, playIn, rounds, champion);
    }

    static String roundName(int round, int conferenceRounds) {
        if (round == conferenceRounds) {
            return "Conference Finals";
        }
        if (round == conferenceRounds - 1) {
            return "Conference Semifinals";
        }
        return round == 1 ? "First Round" : "Round " + round;
    }

    private Season lock(Long seasonId) {
        return seasons.lockById(seasonId).orElseThrow(() -> new NoSuchElementException("Season " + seasonId));
    }
}
