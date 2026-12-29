package com.basketballsim.service;

import com.basketballsim.domain.Referee;
import com.basketballsim.domain.Season;
import com.basketballsim.domain.SeasonStatus;
import com.basketballsim.domain.SeasonTeam;
import com.basketballsim.domain.SeasonType;
import com.basketballsim.domain.Series;
import com.basketballsim.domain.SeriesPhase;
import com.basketballsim.domain.SeriesStage;
import com.basketballsim.domain.Team;
import com.basketballsim.repo.RefereeRepository;
import com.basketballsim.repo.SeasonRepository;
import com.basketballsim.repo.SeasonTeamRepository;
import com.basketballsim.repo.SeriesRepository;
import com.basketballsim.service.RegionBracketPlanner.Feed;
import com.basketballsim.service.RegionBracketPlanner.Plan;
import com.basketballsim.service.RegionBracketPlanner.Slot;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.TreeMap;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * REGION season: hand-picked teams, an optional Play-In and a double-elimination bracket (see
 * {@link RegionBracketPlanner}). No qualifying stage and no regular season. Every game is a single game of the
 * {@code series} table (phase REGION, best of 1), so the series page, hover preview and match detail are shared with
 * the Playoffs and the Cup. Same locking rules as the other services; games are played in waves: every game whose two
 * teams are known is played, then the winners and losers are moved on.
 */
@Service
public class RegionService {

    private final SeasonRepository seasons;
    private final SeasonTeamRepository seasonTeams;
    private final SeriesRepository seriesRepo;
    private final RefereeRepository referees;
    private final PostseasonService postseason;

    public RegionService(SeasonRepository seasons, SeasonTeamRepository seasonTeams, SeriesRepository seriesRepo,
                         RefereeRepository referees, PostseasonService postseason) {
        this.seasons = seasons;
        this.seasonTeams = seasonTeams;
        this.seriesRepo = seriesRepo;
        this.referees = referees;
        this.postseason = postseason;
    }

    /** How many games a simulate call played. */
    public record Played(int games) {
    }

    /** One column of the bracket page: a round and its cards. */
    public record Column(String label, List<BracketView.Card> cards) {
    }

    /** First to fourth place of a finished region season. */
    public record Top4(Team first, Team second, Team third, Team fourth) {
    }

    public record View(Plan plan, List<Column> playIn, List<Column> winner, List<Column> lower,
                       BracketView.Card grandFinal, Top4 top4) {
    }

    // ---------------------------------------------------------------- start

    @Transactional
    public void start(Long seasonId) {
        Season season = lock(seasonId);
        if (season.getType() != SeasonType.REGION) {
            throw new IllegalStateException("Only a region season has a double-elimination bracket.");
        }
        if (season.getStatus() != SeasonStatus.SETUP) {
            throw new IllegalStateException("The season has already started.");
        }
        if (referees.countByDeletedAtIsNull() == 0) {
            throw new IllegalStateException("Add at least one referee first.");
        }
        Map<Integer, Team> bySeed = new HashMap<>();
        for (SeasonTeam st : seasonTeams.findBySeasonId(seasonId)) {
            bySeed.put(st.getSeed(), st.getTeam());
        }
        Plan plan = RegionBracketPlanner.plan(bySeed.size());

        List<Series> created = new ArrayList<>();
        Map<String, Series> byKey = new HashMap<>();
        for (Slot slot : plan.slots()) {
            Series s = new Series(season, SeriesPhase.REGION, null, slot.stage(), slot.round(), slot.slot(),
                    RegionBracketPlanner.BEST_OF);
            created.add(s);
            byKey.put(slot.key(), s);
        }
        for (int i = 0; i < plan.playInPairs().size(); i++) {
            int[] pair = plan.playInPairs().get(i);
            Series s = byKey.get(RegionBracketPlanner.key(SeriesStage.PLAYIN, 0, i));
            s.setTeamA(bySeed.get(pair[0]), pair[0]);
            s.setTeamB(bySeed.get(pair[1]), pair[1]);
            s.setHomeCourtTeam(bySeed.get(pair[0])); // the better seed hosts
        }
        if (plan.hasPlayIn()) {
            season.setStatus(SeasonStatus.PLAY_IN);
        } else {
            fillFirstRound(plan, byKey, bySeed, List.of());
            season.setStatus(SeasonStatus.PLAYOFFS);
        }
        seriesRepo.saveAll(created);
    }

    /**
     * Seats the bracket in the first Winner round: direct seeds first, then the Play-In winners in pair order.
     * Bracket seed b (1..K) plays against bracket seed K+1-b (best against worst, halves alternating).
     */
    private static void fillFirstRound(Plan plan, Map<String, Series> byKey, Map<Integer, Team> bySeed,
                                       List<Series> playInSeries) {
        int k = plan.bracketSize();
        Team[] team = new Team[k + 1];
        int[] seed = new int[k + 1];
        int direct = plan.directSpots();
        for (int b = 1; b <= (direct == 0 ? k : direct); b++) {
            team[b] = bySeed.get(b);
            seed[b] = b;
        }
        for (int i = 0; i < playInSeries.size(); i++) {
            Series s = playInSeries.get(i);
            team[direct + 1 + i] = s.getWinner();
            seed[direct + 1 + i] = s.seedOf(s.getWinner());
        }
        List<int[]> pairings = RegionBracketPlanner.winnerFirstRoundPairings(k);
        for (int i = 0; i < pairings.size(); i++) {
            int a = pairings.get(i)[0];
            int b = pairings.get(i)[1];
            Series s = byKey.get(RegionBracketPlanner.key(SeriesStage.WINNER, 0, i));
            s.setTeamA(team[a], seed[a]);
            s.setTeamB(team[b], seed[b]);
            s.setHomeCourtTeam(seed[a] < seed[b] ? team[a] : team[b]);
        }
    }

    // ------------------------------------------------------------- simulate

    /** Plays every game that is ready (both teams known), then moves the winners and losers on. */
    @Transactional
    public Played simulateNextRound(Long seasonId) {
        return run(seasonId, true);
    }

    /** Plays one ready game of the bracket (any stage) and moves its winner and loser on. No "simulate all" exists. */
    @Transactional
    public Played playSeries(Long seasonId, Long seriesId) {
        Season season = lock(seasonId);
        if (season.getStatus() != SeasonStatus.PLAY_IN && season.getStatus() != SeasonStatus.PLAYOFFS) {
            throw new IllegalStateException("The region season is not running.");
        }
        Series series = seriesRepo.findById(seriesId)
                .filter(s -> s.getSeason().getId().equals(seasonId) && s.getPhase() == SeriesPhase.REGION)
                .orElseThrow(() -> new NoSuchElementException("Series " + seriesId));
        if (series.isComplete()) {
            throw new IllegalStateException("This game is already played.");
        }
        if (!series.isReady()) {
            throw new IllegalStateException("This game is waiting for its teams.");
        }
        List<Referee> pool = referees.findAllByDeletedAtIsNullOrderByNameAsc();
        if (pool.isEmpty()) {
            throw new IllegalStateException("Add at least one referee first.");
        }
        int played = postseason.playOut(series, season, pool);
        advance(season, RegionBracketPlanner.plan(season.getTeamCount()), seriesRepo.findBySeasonId(seasonId));
        return new Played(played);
    }

    private Played run(Long seasonId, boolean singleWave) { // singleWave is always true now: no simulate-all
        Season season = lock(seasonId);
        if (season.getStatus() != SeasonStatus.PLAY_IN && season.getStatus() != SeasonStatus.PLAYOFFS) {
            throw new IllegalStateException("The region season is not running.");
        }
        List<Referee> pool = referees.findAllByDeletedAtIsNullOrderByNameAsc();
        if (pool.isEmpty()) {
            throw new IllegalStateException("Add at least one referee first.");
        }
        Plan plan = RegionBracketPlanner.plan(season.getTeamCount());

        int played = 0;
        while (season.getStatus() != SeasonStatus.COMPLETED) {
            List<Series> all = seriesRepo.findBySeasonId(seasonId);
            List<Series> ready = all.stream()
                    .filter(s -> s.getPhase() == SeriesPhase.REGION && s.isReady() && !s.isComplete())
                    .sorted(Comparator.comparingInt((Series s) -> s.getStage().ordinal())
                            .thenComparingInt(Series::getRoundNo).thenComparingInt(Series::getSlot))
                    .toList();
            if (ready.isEmpty()) {
                throw new IllegalStateException("No game is ready to play: the bracket is stuck.");
            }
            for (Series s : ready) {
                played += postseason.playOut(s, season, pool);
            }
            advance(season, plan, all);
            if (singleWave) {
                break;
            }
        }
        return new Played(played);
    }

    // -------------------------------------------------------------- advance

    /** Moves winners and losers of finished games into the games they feed (idempotent) and updates the status. */
    private void advance(Season season, Plan plan, List<Series> all) {
        Map<String, Series> byKey = new HashMap<>();
        for (Series s : all) {
            if (s.getPhase() == SeriesPhase.REGION) {
                byKey.put(RegionBracketPlanner.key(s.getStage(), s.getRoundNo(), s.getSlot()), s);
            }
        }
        for (Map.Entry<String, Series> e : byKey.entrySet()) {
            Series s = e.getValue();
            if (!s.isComplete()) {
                continue;
            }
            for (Feed f : plan.winnerFeeds().getOrDefault(e.getKey(), List.of())) {
                place(byKey, f, s, s.getWinner());
            }
            for (Feed f : plan.loserFeeds().getOrDefault(e.getKey(), List.of())) {
                place(byKey, f, s, s.loser());
            }
        }

        if (season.getStatus() == SeasonStatus.PLAY_IN) {
            List<Series> playIn = new ArrayList<>();
            for (int i = 0; i < plan.playInPairs().size(); i++) {
                playIn.add(byKey.get(RegionBracketPlanner.key(SeriesStage.PLAYIN, 0, i)));
            }
            if (playIn.stream().allMatch(Series::isComplete)) {
                Map<Integer, Team> bySeed = new HashMap<>();
                for (SeasonTeam st : seasonTeams.findBySeasonId(season.getId())) {
                    bySeed.put(st.getSeed(), st.getTeam());
                }
                fillFirstRound(plan, byKey, bySeed, playIn);
                season.setStatus(SeasonStatus.PLAYOFFS);
            }
        }
        Series grand = byKey.get(RegionBracketPlanner.key(SeriesStage.GRAND, 0, 0));
        if (grand != null && grand.isComplete()) {
            season.setStatus(SeasonStatus.COMPLETED);
        }
    }

    /** Puts {@code team} in the slot the feed names (if still empty); the better seed gets home court. */
    private static void place(Map<String, Series> byKey, Feed feed, Series from, Team team) {
        Series target = byKey.get(feed.to());
        if (target == null) {
            throw new IllegalStateException("Region bracket feed target missing: " + feed.to());
        }
        int seed = from.seedOf(team);
        if (feed.teamA() && target.getTeamA() == null) {
            target.setTeamA(team, seed);
        } else if (!feed.teamA() && target.getTeamB() == null) {
            target.setTeamB(team, seed);
        }
        if (target.isReady() && target.getHomeCourtTeam() == null) {
            target.setHomeCourtTeam(target.getSeedA() < target.getSeedB() ? target.getTeamA() : target.getTeamB());
        }
    }

    // ----------------------------------------------------------------- view

    /** Top 4 of the region season from its series (all null until the games are decided). */
    public static Top4 top4(List<Series> all) {
        Team first = null;
        Team second = null;
        Team third = null;
        Team fourth = null;
        for (Series s : all) {
            if (s.getPhase() != SeriesPhase.REGION || !s.isComplete()) {
                continue;
            }
            switch (s.getStage()) {
                case GRAND -> {
                    first = s.getWinner();
                    second = s.loser();
                }
                case LFINAL -> third = s.loser();
                case FOURTH -> fourth = s.loser();
                default -> {
                }
            }
        }
        return new Top4(first, second, third, fourth);
    }

    /** "Lower Final (3rd)", "Winner R2" ... for the page of one game. */
    public static String labelOf(Series series) {
        Plan plan = RegionBracketPlanner.plan(series.getSeason().getTeamCount());
        String key = RegionBracketPlanner.key(series.getStage(), series.getRoundNo(), series.getSlot());
        return plan.slots().stream().filter(s -> s.key().equals(key)).map(Slot::label).findFirst().orElse("Region");
    }

    @Transactional(readOnly = true)
    public View view(Long seasonId) {
        Season season = seasons.findById(seasonId).orElseThrow(() -> new NoSuchElementException("Season " + seasonId));
        Plan plan = RegionBracketPlanner.plan(season.getTeamCount());
        Map<String, String> labels = new HashMap<>();
        for (Slot slot : plan.slots()) {
            labels.put(slot.key(), slot.label());
        }
        List<Series> all = seriesRepo.findBySeasonId(seasonId);
        Function<Series, String> scoreOf = postseason.scoreText(seasonId);
        Function<Series, Long> previewOf = postseason.previewIds(seasonId);

        Map<Integer, List<Series>> playIn = new TreeMap<>();
        Map<Integer, List<Series>> winner = new TreeMap<>();
        Map<Integer, List<Series>> lower = new TreeMap<>();
        Series grand = null;
        for (Series s : all) {
            if (s.getPhase() != SeriesPhase.REGION) {
                continue;
            }
            switch (s.getStage()) {
                case PLAYIN -> playIn.computeIfAbsent(s.getRoundNo(), r -> new ArrayList<>()).add(s);
                case WINNER -> winner.computeIfAbsent(s.getRoundNo(), r -> new ArrayList<>()).add(s);
                case LOWER, FOURTH, LFINAL -> lower.computeIfAbsent(s.getRoundNo(), r -> new ArrayList<>()).add(s);
                case GRAND -> grand = s;
                default -> {
                }
            }
        }
        BracketView.Card grandCard = grand == null ? null
                : BracketView.card(grand, labels.get(RegionBracketPlanner.key(grand.getStage(), 0, 0)), scoreOf, previewOf);
        return new View(plan, columns(playIn, labels, scoreOf, previewOf), columns(winner, labels, scoreOf, previewOf),
                columns(lower, labels, scoreOf, previewOf), grandCard, top4(all));
    }

    private static List<Column> columns(Map<Integer, List<Series>> byRound, Map<String, String> labels,
                                        Function<Series, String> scoreOf, Function<Series, Long> previewOf) {
        List<Column> columns = new ArrayList<>();
        for (List<Series> round : byRound.values()) {
            round.sort(Comparator.comparingInt(Series::getSlot));
            List<BracketView.Card> cards = new ArrayList<>();
            for (Series s : round) {
                String label = labels.get(RegionBracketPlanner.key(s.getStage(), s.getRoundNo(), s.getSlot()));
                cards.add(BracketView.card(s, label, scoreOf, previewOf));
            }
            columns.add(new Column(cards.get(0).label(), cards));
        }
        return columns;
    }

    private Season lock(Long seasonId) {
        return seasons.lockById(seasonId).orElseThrow(() -> new NoSuchElementException("Season " + seasonId));
    }
}
