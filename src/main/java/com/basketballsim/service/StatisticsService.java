package com.basketballsim.service;

import com.basketballsim.domain.Guild;
import com.basketballsim.domain.Season;
import com.basketballsim.domain.Series;
import com.basketballsim.domain.SeasonType;
import com.basketballsim.domain.SeriesPhase;
import com.basketballsim.domain.SeriesStage;
import com.basketballsim.domain.Team;
import com.basketballsim.repo.CupGameRepository;
import com.basketballsim.repo.GameRepository;
import com.basketballsim.repo.GuildRepository;
import com.basketballsim.repo.ScoreLine;
import com.basketballsim.repo.SeasonRepository;
import com.basketballsim.repo.SeriesGameRepository;
import com.basketballsim.repo.SeriesRepository;
import com.basketballsim.repo.TeamRepository;
import com.basketballsim.service.StatisticsCalculator.Champion;
import com.basketballsim.service.StatisticsCalculator.FinalResult;
import com.basketballsim.service.StatisticsCalculator.GuildTotals;
import com.basketballsim.service.StatisticsCalculator.Line;
import com.basketballsim.service.StatisticsCalculator.TeamInfo;
import com.basketballsim.service.StatisticsCalculator.TeamTotals;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Loads results of every season and hands them to {@link StatisticsCalculator}. Read only. */
@Service
@Transactional(readOnly = true)
public class StatisticsService {

    /** teamsById / teamsByName give the pages the colours and shirt of a team for its badge (names are unique). */
    public record Overview(SeasonType type, List<TeamTotals> teams, List<GuildTotals> guilds, List<Champion> champions,
                           List<TeamTotals> leagueBoard, List<TeamTotals> cupBoard,
                           Map<Long, Team> teamsById, Map<String, Team> teamsByName) {
    }

    public record HeadToHead(Team a, Team b, Line regular, Line playoffs, Line cup) {
    }

    /** Statistics of one season (regular season games only for the tables; titles from its Finals and Cup final). */
    public record SeasonStats(Season season, List<TeamTotals> teams, List<TeamTotals> bestOffense,
                              List<TeamTotals> bestDefense, List<ScoreLine> biggestWins,
                              List<ScoreLine> highestScoring, FinalResult podium, int games, double averagePoints,
                              Map<Long, Team> teamsById) {
    }

    private static final int BOARD_SIZE = 5;

    private final SeasonRepository seasons;
    private final TeamRepository teams;
    private final GuildRepository guilds;
    private final GameRepository games;
    private final CupGameRepository cupGames;
    private final SeriesRepository series;
    private final SeriesGameRepository seriesGames;

    public StatisticsService(SeasonRepository seasons, TeamRepository teams, GuildRepository guilds, GameRepository games,
                             CupGameRepository cupGames, SeriesRepository series, SeriesGameRepository seriesGames) {
        this.seasons = seasons;
        this.teams = teams;
        this.guilds = guilds;
        this.games = games;
        this.cupGames = cupGames;
        this.series = series;
        this.seriesGames = seriesGames;
    }

    /** Whether at least one season of this type exists (lets a page skip the queries of an empty section). */
    public boolean hasSeasons(SeasonType type) {
        return seasons.existsByType(type);
    }

    /** @param type LEAGUE, CUP, or null for every type (League and Cup results stay in separate columns) */
    public Overview overview(SeasonType type) {
        List<Team> allTeams = teams.findAllByOrderByNameAsc();
        List<TeamInfo> infos = new ArrayList<>();
        Map<Long, String> names = new LinkedHashMap<>();
        Map<Long, Team> byId = new LinkedHashMap<>();
        Map<String, Team> byName = new LinkedHashMap<>();
        for (Team t : allTeams) {
            byId.put(t.getId(), t);
            byName.put(t.getName(), t);
            List<Long> guildIds = t.getGuilds().stream().map(Guild::getId).toList();
            infos.add(new TeamInfo(t.getId(), t.getName(), guildIds, guildIds.isEmpty() ? null : t.getGuildNames()));
            names.put(t.getId(), t.getName());
        }
        // REGION is its own page: its results use the second ("cup") medal slot and are never mixed with the others
        boolean region = type == SeasonType.REGION;
        List<FinalResult> finals = type == SeasonType.CUP || region ? List.of() : podiums(SeriesPhase.PLAYOFFS);
        List<FinalResult> cupFinals = type == SeasonType.LEAGUE ? List.of()
                : (region ? regionPodiums() : podiums(SeriesPhase.CUP));
        List<ScoreLine> scores = new ArrayList<>();
        if (type != SeasonType.CUP && !region) {
            scores.addAll(games.findAllPlayedScores());
        }
        if (type != SeasonType.LEAGUE && !region) {
            scores.addAll(cupGames.findAllPlayedScores());
        }
        if (region) {
            scores.addAll(seriesGames.findPlayedScores(SeriesPhase.REGION));
        }
        List<TeamTotals> totals = StatisticsCalculator.allTime(infos, scores, finals, cupFinals);
        Map<Long, String> guildNames = new LinkedHashMap<>();
        for (Guild g : guilds.findAllByOrderByNameAsc()) {
            guildNames.put(g.getId(), g.getName());
        }
        return new Overview(type, totals, StatisticsCalculator.byGuild(guildNames, totals),
                StatisticsCalculator.champions(finals, cupFinals, region ? SeasonType.REGION : SeasonType.CUP, names),
                StatisticsCalculator.medalBoard(totals, true), StatisticsCalculator.medalBoard(totals, false),
                byId, byName);
    }

    /** Both teams must exist; the same team on both sides is refused. */
    public HeadToHead headToHead(Long aId, Long bId) {
        if (aId.equals(bId)) {
            throw new IllegalArgumentException("Pick two different teams.");
        }
        Team a = teams.findById(aId).orElseThrow(() -> new NoSuchElementException("Team " + aId));
        Team b = teams.findById(bId).orElseThrow(() -> new NoSuchElementException("Team " + bId));
        Line regular = StatisticsCalculator.headToHead(aId, bId, games.findAllPlayedScores());

        List<ScoreLine> playoffs = new ArrayList<>(seriesGames.findPlayedScores(SeriesPhase.PLAY_IN));
        playoffs.addAll(seriesGames.findPlayedScores(SeriesPhase.PLAYOFFS));
        List<ScoreLine> cup = new ArrayList<>(cupGames.findAllPlayedScores());
        cup.addAll(seriesGames.findPlayedScores(SeriesPhase.CUP));
        return new HeadToHead(a, b, regular, StatisticsCalculator.headToHead(aId, bId, playoffs),
                StatisticsCalculator.headToHead(aId, bId, cup));
    }

    public SeasonStats season(Long seasonId) {
        Season season = seasons.findById(seasonId).orElseThrow(() -> new NoSuchElementException("Season " + seasonId));
        List<Team> allTeams = teams.findAllByOrderByNameAsc();
        List<TeamInfo> infos = new ArrayList<>();
        Map<Long, String> names = new LinkedHashMap<>();
        Map<Long, Team> byId = new LinkedHashMap<>();
        for (Team t : allTeams) {
            infos.add(new TeamInfo(t.getId(), t.getName(), List.of(), null));
            names.put(t.getId(), t.getName());
            byId.put(t.getId(), t);
        }
        boolean cup = season.getType() == SeasonType.CUP;
        boolean region = season.getType() == SeasonType.REGION;
        List<ScoreLine> allScores = cup ? cupGames.findAllPlayedScores()
                : (region ? seriesGames.findPlayedScores(SeriesPhase.REGION) : games.findAllPlayedScores());
        List<ScoreLine> scores = allScores.stream()
                .filter(g -> g.seasonId().equals(seasonId)).toList();
        List<FinalResult> finals = cup || region ? List.<FinalResult>of() : podiums(SeriesPhase.PLAYOFFS).stream()
                .filter(f -> f.seasonId() == seasonId).toList();
        List<FinalResult> cups = region ? regionPodium(season)
                : (!cup ? List.<FinalResult>of() : podiums(SeriesPhase.CUP).stream()
                .filter(f -> f.seasonId() == seasonId).toList());

        List<TeamTotals> rows = new ArrayList<>(StatisticsCalculator.allTime(infos, scores, finals, cups).stream()
                .filter(r -> r.games() > 0).toList());
        rows.sort(Comparator.comparingDouble(TeamTotals::pct).reversed()
                .thenComparing(Comparator.comparingInt(TeamTotals::diff).reversed())
                .thenComparing(r -> r.team().name()));
        List<TeamTotals> offense = rows.stream()
                .sorted(Comparator.comparingDouble((TeamTotals r) -> r.pointsFor() / (double) r.games()).reversed())
                .limit(BOARD_SIZE).toList();
        List<TeamTotals> defense = rows.stream()
                .sorted(Comparator.comparingDouble((TeamTotals r) -> r.pointsAgainst() / (double) r.games()))
                .limit(BOARD_SIZE).toList();
        List<ScoreLine> wins = scores.stream()
                .sorted(Comparator.comparingInt((ScoreLine g) -> Math.abs(g.homeScore() - g.awayScore())).reversed())
                .limit(BOARD_SIZE).toList();
        List<ScoreLine> high = scores.stream()
                .sorted(Comparator.comparingInt((ScoreLine g) -> g.homeScore() + g.awayScore()).reversed())
                .limit(BOARD_SIZE).toList();
        FinalResult podium = (cup || region ? cups : finals).stream().findFirst().orElse(null); // only a COMPLETED season has one
        double average = scores.isEmpty() ? 0.0
                : scores.stream().mapToInt(g -> g.homeScore() + g.awayScore()).sum() / (2.0 * scores.size());
        return new SeasonStats(season, rows, offense, defense, wins, high,
                podium, scores.size(), average, byId);
    }

    /** Top 4 of every COMPLETED region season. */
    private List<FinalResult> regionPodiums() {
        List<FinalResult> out = new ArrayList<>();
        for (Season s : seasons.findAllByTypeOrderBySeasonNumberDesc(SeasonType.REGION)) {
            if (s.getStatus() == com.basketballsim.domain.SeasonStatus.COMPLETED) {
                out.addAll(regionPodium(s));
            }
        }
        return out;
    }

    /** Top 4 of a COMPLETED region season (Grand Final, Lower Final loser, 4th-place match loser); empty otherwise. */
    private List<FinalResult> regionPodium(Season season) {
        RegionService.Top4 top = RegionService.top4(series.findBySeasonId(season.getId()));
        if (top.first() == null) {
            return List.of();
        }
        return List.of(new FinalResult(season.getId(), season.getSeasonNumber(), season.getName(), top.first().getId(),
                top.second().getId(), top.third() == null ? null : top.third().getId(),
                top.fourth() == null ? null : top.fourth().getId()));
    }

    /** Active teams only (the head-to-head dropdowns); history keeps showing deleted ones. */
    public List<Team> allTeams() {
        return teams.findAllByDeletedAtIsNullOrderByNameAsc();
    }

    /** Top 4 of every COMPLETED season of a phase: Finals (1st, 2nd) and third-place game (3rd, 4th). */
    private List<FinalResult> podiums(SeriesPhase phase) {
        Map<Long, Series> thirds = new LinkedHashMap<>();
        for (Series s : series.findDecided(phase, SeriesStage.THIRD)) {
            thirds.put(s.getSeason().getId(), s);
        }
        List<FinalResult> out = new ArrayList<>();
        for (Series s : series.findDecided(phase, SeriesStage.FINAL)) {
            Series third = thirds.get(s.getSeason().getId());
            out.add(new FinalResult(s.getSeason().getId(), s.getSeason().getSeasonNumber(), s.getSeason().getName(),
                    s.getWinner().getId(), s.loser().getId(),
                    third == null ? null : third.getWinner().getId(), third == null ? null : third.loser().getId()));
        }
        return out;
    }
}
