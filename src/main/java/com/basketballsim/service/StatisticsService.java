package com.basketballsim.service;

import com.basketballsim.domain.Guild;
import com.basketballsim.domain.Series;
import com.basketballsim.domain.SeriesPhase;
import com.basketballsim.domain.Team;
import com.basketballsim.repo.CupGameRepository;
import com.basketballsim.repo.GameRepository;
import com.basketballsim.repo.GuildRepository;
import com.basketballsim.repo.ScoreLine;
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

    public record Overview(List<TeamTotals> teams, List<GuildTotals> guilds, List<Champion> champions) {
    }

    public record HeadToHead(Team a, Team b, Line regular, Line playoffs, Line cup) {
    }

    private final TeamRepository teams;
    private final GuildRepository guilds;
    private final GameRepository games;
    private final CupGameRepository cupGames;
    private final SeriesRepository series;
    private final SeriesGameRepository seriesGames;

    public StatisticsService(TeamRepository teams, GuildRepository guilds, GameRepository games,
                             CupGameRepository cupGames, SeriesRepository series, SeriesGameRepository seriesGames) {
        this.teams = teams;
        this.guilds = guilds;
        this.games = games;
        this.cupGames = cupGames;
        this.series = series;
        this.seriesGames = seriesGames;
    }

    public Overview overview() {
        List<Team> allTeams = teams.findAllByOrderByNameAsc();
        List<TeamInfo> infos = new ArrayList<>();
        Map<Long, String> names = new LinkedHashMap<>();
        for (Team t : allTeams) {
            Guild g = t.getGuild();
            infos.add(new TeamInfo(t.getId(), t.getName(), g == null ? null : g.getId(), g == null ? null : g.getName()));
            names.put(t.getId(), t.getName());
        }
        List<FinalResult> finals = finals(SeriesPhase.PLAYOFFS);
        List<FinalResult> cupFinals = finals(SeriesPhase.CUP);
        List<TeamTotals> totals = StatisticsCalculator.allTime(infos, games.findAllPlayedScores(), finals, cupFinals);
        Map<Long, String> guildNames = new LinkedHashMap<>();
        for (Guild g : guilds.findAllByOrderByNameAsc()) {
            guildNames.put(g.getId(), g.getName());
        }
        return new Overview(totals, StatisticsCalculator.byGuild(guildNames, totals),
                StatisticsCalculator.champions(finals, cupFinals, names));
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

    public List<Team> allTeams() {
        return teams.findAllByOrderByNameAsc();
    }

    private List<FinalResult> finals(SeriesPhase phase) {
        List<FinalResult> out = new ArrayList<>();
        for (Series s : series.findDecidedFinals(phase)) {
            out.add(new FinalResult(s.getSeason().getId(), s.getSeason().getSeasonNumber(), s.getSeason().getName(),
                    s.getWinner().getId(), s.loser().getId()));
        }
        return out;
    }
}
