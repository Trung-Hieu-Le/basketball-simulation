package com.basketballsim.service;

import com.basketballsim.domain.Conference;
import com.basketballsim.domain.Game;
import com.basketballsim.domain.GameStatus;
import com.basketballsim.domain.Referee;
import com.basketballsim.domain.Season;
import com.basketballsim.domain.SeasonStatus;
import com.basketballsim.domain.SeasonTeam;
import com.basketballsim.domain.SeasonType;
import com.basketballsim.domain.Team;
import com.basketballsim.repo.GameRepository;
import com.basketballsim.repo.RefereeRepository;
import com.basketballsim.repo.SeasonRepository;
import com.basketballsim.repo.SeasonTeamRepository;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Regular season: generate the schedule, simulate it round by round (or all at once), compute standings.
 * Every write takes a row lock on the season first, so two clicks or two tabs at once cannot generate a schedule
 * twice or play a game twice: the second request waits, then sees the new state and is refused.
 */
@Service
public class RegularSeasonService {

    private final SeasonRepository seasons;
    private final SeasonTeamRepository seasonTeams;
    private final GameRepository games;
    private final RefereeRepository referees;
    private final MatchService matchService;
    private final EloRatingService elo;

    public RegularSeasonService(SeasonRepository seasons, SeasonTeamRepository seasonTeams, GameRepository games,
                                RefereeRepository referees, MatchService matchService, EloRatingService elo) {
        this.seasons = seasons;
        this.seasonTeams = seasonTeams;
        this.games = games;
        this.referees = referees;
        this.matchService = matchService;
        this.elo = elo;
    }

    /** Result of a simulate call: the last round that was played and how many games were played. */
    public record Played(int lastRound, int games) {
    }

    /** @return number of games created */
    @Transactional
    public int generateSchedule(Long seasonId) {
        Season season = lock(seasonId);
        if (season.getStatus() != SeasonStatus.SETUP) {
            throw new IllegalStateException("The schedule of this season was already generated.");
        }
        List<Referee> refereePool = referees.findAllByDeletedAtIsNullOrderByNameAsc();
        if (refereePool.isEmpty()) {
            throw new IllegalStateException("Add at least one referee before generating a schedule.");
        }
        if (season.getType() != SeasonType.LEAGUE) {
            throw new IllegalStateException("Only a league season has a regular season; start the cup instead.");
        }
        Map<Conference, List<Team>> byConference = new EnumMap<>(Conference.class);
        for (SeasonTeam st : seasonTeams.findBySeasonIdOrderByConferenceAscDivisionAsc(seasonId)) {
            byConference.computeIfAbsent(st.getConference(), k -> new ArrayList<>()).add(st.getTeam());
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<Game> created = new ArrayList<>();
        // Single round robin inside each conference (n - 1 games per team); rounds are numbered per conference, so
        // round r of every conference is played together. A conference with an odd n has one rest team per round.
        for (List<Team> teams : byConference.values()) {
            if (teams.size() < 2) {
                throw new IllegalStateException("A conference needs at least 2 teams, found " + teams.size() + ".");
            }
            // Shuffle only decides which teams get the extra home game; balance holds for any order.
            Collections.shuffle(teams, random);
            for (ScheduleGenerator.Pairing p : ScheduleGenerator.singleRoundRobin(teams.size())) {
                Referee referee = refereePool.get(random.nextInt(refereePool.size())); // independent of the teams
                created.add(new Game(season, p.round(), teams.get(p.home()), teams.get(p.away()), referee, random.nextLong()));
            }
        }
        games.saveAll(created);
        season.setStatus(SeasonStatus.ACTIVE);
        return created.size();
    }

    /**
     * Plays the lowest round that still has unplayed games.
     *
     * @param expectedRound the round the page showed as "next" (null = don't check). A double click or a second tab
     *                      arrives after that round was played and is refused instead of silently playing the next one.
     */
    @Transactional
    public Played simulateNextRound(Long seasonId, Integer expectedRound) {
        Season season = lockActive(seasonId);
        int round = games.firstOpenRound(seasonId);
        if (round == 0) {
            finishIfDone(season);
            return new Played(0, 0);
        }
        if (expectedRound != null && expectedRound != round) {
            throw new IllegalStateException(
                    "Round " + expectedRound + " was already played (next is round " + round + "). Reload and try again.");
        }
        return play(season, games.findOpenInRound(seasonId, round));
    }

    @Transactional
    public Played simulateAll(Long seasonId) {
        Season season = lockActive(seasonId);
        return play(season, games.findOpen(seasonId));
    }

    private Played play(Season season, List<Game> toPlay) {
        int lastRound = 0;
        int count = 0;
        for (Game g : toPlay) {
            if (g.getStatus() != GameStatus.SCHEDULED) {
                continue; // defensive: findOpen only returns scheduled games
            }
            MatchService.Played played = matchService.simulate(
                    g.getHomeTeam(), g.getAwayTeam(), g.getReferee().getId(), g.getSeed(), season.getMeta());
            g.markPlayed(played.result().getHomeScore(), played.result().getAwayScore(), played.result().getOvertimes());
            elo.applyResult(g.getHomeTeam(), g.getAwayTeam(), g.getHomeScore(), g.getAwayScore());
            lastRound = Math.max(lastRound, g.getRoundNo());
            count++;
        }
        finishIfDone(season);
        return new Played(lastRound, count);
    }

    /** The count query flushes the games marked as played first, so it sees this transaction's work. */
    private void finishIfDone(Season season) {
        if (games.countBySeasonIdAndStatus(season.getId(), GameStatus.SCHEDULED) == 0) {
            season.setStatus(SeasonStatus.REGULAR_COMPLETE); // the season itself ends after the Finals
        }
    }

    private Season lock(Long seasonId) {
        return seasons.lockById(seasonId).orElseThrow(() -> new NoSuchElementException("Season " + seasonId));
    }

    private Season lockActive(Long seasonId) {
        Season season = lock(seasonId);
        if (season.getType() != com.basketballsim.domain.SeasonType.LEAGUE) {
            throw new IllegalStateException("Only a league season has a regular season.");
        }
        if (season.getStatus() == SeasonStatus.SETUP) {
            throw new IllegalStateException("Generate the schedule first.");
        }
        if (season.getStatus() != SeasonStatus.ACTIVE) {
            throw new IllegalStateException("The regular season is already finished.");
        }
        return season;
    }

    /** Every team of the season, best first (wins, point difference, points scored, name), from played games. */
    @Transactional(readOnly = true)
    public List<StandingsCalculator.Row> ranking(Long seasonId) {
        List<StandingsCalculator.TeamRef> refs = new ArrayList<>();
        for (SeasonTeam st : seasonTeams.findBySeasonIdOrderByConferenceAscDivisionAsc(seasonId)) {
            refs.add(new StandingsCalculator.TeamRef(
                    st.getTeam().getId(), st.getTeam().getName(), st.getConference(), st.getDivision()));
        }
        List<StandingsCalculator.GameScore> scores = new ArrayList<>();
        for (Game g : games.findPlayed(seasonId)) {
            scores.add(new StandingsCalculator.GameScore(
                    g.getHomeTeam().getId(), g.getAwayTeam().getId(), g.getHomeScore(), g.getAwayScore()));
        }
        return StandingsCalculator.compute(refs, scores);
    }

    /** Standings per conference ("East" ... "South"), each list ordered best first (this is the seeding order). */
    @Transactional(readOnly = true)
    public Map<Conference, List<StandingsCalculator.Row>> conferenceStandings(Long seasonId) {
        Map<Conference, List<StandingsCalculator.Row>> byConference = new EnumMap<>(Conference.class);
        for (Conference c : Conference.values()) {
            byConference.put(c, new ArrayList<>());
        }
        for (StandingsCalculator.Row r : ranking(seasonId)) {
            byConference.get(r.conference()).add(r);
        }
        return byConference;
    }

    /**
     * Standings per "East - Division 1" ... "South - Division 3" (same labels and order as the team groups), each
     * list ordered best first. Built from played games.
     */
    @Transactional(readOnly = true)
    public Map<String, List<StandingsCalculator.Row>> standings(Long seasonId) {
        List<StandingsCalculator.Row> rows = new ArrayList<>(ranking(seasonId));
        // stable sort: group order (conference, division); rank order inside a group is kept
        rows.sort(Comparator.comparing(StandingsCalculator.Row::conference)
                .thenComparingInt(StandingsCalculator.Row::division));
        Map<String, List<StandingsCalculator.Row>> grouped = new LinkedHashMap<>();
        for (StandingsCalculator.Row r : rows) {
            String key = SeasonService.groupLabel(r.conference(), r.division());
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(r);
        }
        return grouped;
    }
}
