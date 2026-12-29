package com.basketballsim.web;

import com.basketballsim.domain.Game;
import com.basketballsim.domain.GameStatus;
import com.basketballsim.domain.Season;
import com.basketballsim.domain.SeasonStatus;
import com.basketballsim.domain.SeasonType;
import com.basketballsim.engine.SeasonMeta;
import com.basketballsim.repo.GameRepository;
import com.basketballsim.repo.RefereeRepository;
import com.basketballsim.repo.RegionRepository;
import com.basketballsim.repo.SeasonRepository;
import com.basketballsim.repo.TeamRepository;
import com.basketballsim.service.MatchService;
import com.basketballsim.service.PostseasonPlanner;
import com.basketballsim.service.PostseasonService;
import com.basketballsim.service.RegionBracketPlanner;
import com.basketballsim.service.RegularSeasonService;
import com.basketballsim.service.SeasonService;
import com.basketballsim.service.StandingsCalculator;
import com.basketballsim.domain.Series;
import com.basketballsim.domain.SeriesPhase;
import com.basketballsim.domain.SeriesStage;
import com.basketballsim.domain.Team;
import com.basketballsim.repo.SeriesRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Seasons of both types (LEAGUE and CUP) and the regular season of a league season. */
@Controller
@RequestMapping("/seasons")
public class SeasonController {

    private static final String BUSY = "The season is busy with another request, try again in a moment.";

    /** One row of a conference table: its rank, the standing and how the postseason treats it. */
    public record StandingRow(int rank, StandingsCalculator.Row row, String tier) {
    }

    private final SeasonRepository seasons;
    private final TeamRepository teams;
    private final RegionRepository regions;
    private final GameRepository games;
    private final RefereeRepository referees;
    private final SeasonService seasonService;
    private final RegularSeasonService regularSeason;
    private final MatchService matchService;
    private final PostseasonService postseason;
    private final SeriesRepository seriesRepo;

    public SeasonController(SeasonRepository seasons, TeamRepository teams, RegionRepository regions, GameRepository games,
                            RefereeRepository referees, SeasonService seasonService,
                            RegularSeasonService regularSeason, MatchService matchService,
                            PostseasonService postseason, SeriesRepository seriesRepo) {
        this.seriesRepo = seriesRepo;
        this.seasons = seasons;
        this.teams = teams;
        this.regions = regions;
        this.games = games;
        this.referees = referees;
        this.seasonService = seasonService;
        this.regularSeason = regularSeason;
        this.matchService = matchService;
        this.postseason = postseason;
    }

    /** @param type league (default) or cup */
    @GetMapping
    public String index(@RequestParam(required = false) String type, Model model) {
        SeasonType t = SeasonType.parseOrDefault(type);
        model.addAttribute("type", t);
        model.addAttribute("seasons", seasons.findAllByTypeOrderBySeasonNumberDesc(t));
        model.addAttribute("champions", champions(t));
        return "seasons/index";
    }

    /** Champion of every COMPLETED season of a type (Finals winner; Grand Final winner for a region season). */
    private Map<Long, Team> champions(SeasonType t) {
        List<Series> decided = switch (t) {
            case LEAGUE -> seriesRepo.findDecided(SeriesPhase.PLAYOFFS, SeriesStage.FINAL);
            case CUP -> seriesRepo.findDecided(SeriesPhase.CUP, SeriesStage.FINAL);
            case REGION -> seriesRepo.findDecided(SeriesPhase.REGION, SeriesStage.GRAND);
        };
        Map<Long, Team> map = new HashMap<>();
        for (Series s : decided) {
            map.put(s.getSeason().getId(), s.getWinner());
        }
        return map;
    }

    @GetMapping("/new")
    public String create(@RequestParam(required = false) String type, Model model) {
        long available = teams.countByDeletedAtIsNull();
        model.addAttribute("type", SeasonType.parseOrDefault(type));
        model.addAttribute("available", available);
        model.addAttribute("teamCounts", SeasonService.allowedTeamCounts(available));
        model.addAttribute("allTeams", teams.findAllByDeletedAtIsNullOrderByNameAsc());
        model.addAttribute("regionList", regions.findAllByOrderByNameAsc());
        model.addAttribute("groups", SeasonService.GROUPS);
        model.addAttribute("regionMin", RegionBracketPlanner.MIN_TEAMS);
        model.addAttribute("regionMax", available);
        model.addAttribute("nextSeasonNumber", seasonService.nextSeasonNumber());
        model.addAttribute("metas", SeasonMeta.values());
        return "seasons/new";
    }

    /** @param meta empty = draw a random meta; an unknown value is rejected with 400 by the enum conversion */
    @PostMapping
    public String store(@RequestParam(required = false) String type, @RequestParam(required = false) Integer teamCount,
                        @RequestParam(required = false) SeasonMeta meta,
                        @RequestParam(required = false) List<Long> teamIds, RedirectAttributes flash) {
        SeasonType t = SeasonType.parseOrDefault(type);
        try {
            Season season = t == SeasonType.REGION
                    ? seasonService.createRegion(teamIds == null ? 0 : teamIds.size(), meta, teamIds)
                    : seasonService.create(t, teamCount == null ? 0 : teamCount, meta, teamIds);
            flash.addFlashAttribute("message", season.getName() + " created.");
            return "redirect:/seasons/" + season.getId();
        } catch (IllegalArgumentException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/seasons/new?type=" + t.name();
        }
    }

    /** Deletes every season of one type (like football's "Delete all seasons"); ELO is not given back. */
    @PostMapping("/destroy-all")
    public String destroyAll(@RequestParam(required = false) String type, RedirectAttributes flash) {
        SeasonType t = SeasonType.parseOrDefault(type);
        int count = seasonService.deleteAll(t);
        flash.addFlashAttribute("message", count + " " + t.getLabel().toLowerCase() + " season(s) deleted.");
        return "redirect:/seasons?type=" + t.name();
    }

    /**
     * @param round round to list (default: the first round with unplayed games, or the last round when done)
     * @param game  id of a played game of that round to show in detail under the table
     */
    @GetMapping("/{id}")
    public String show(@PathVariable Long id, @RequestParam(required = false) Integer round,
                       @RequestParam(required = false) Long game, Model model) {
        Season season = seasons.findById(id).orElseThrow(() -> new NotFound("Season " + id));
        if (season.getType() == SeasonType.CUP) {
            return "redirect:/seasons/" + id + "/cup";
        }
        if (season.getType() == SeasonType.REGION) {
            return "redirect:/seasons/" + id + "/region";
        }
        model.addAttribute("season", season);
        model.addAttribute("groups", seasonService.groupedTeams(id));
        model.addAttribute("refereeCount", referees.countByDeletedAtIsNull());

        if (season.getStatus() != SeasonStatus.SETUP) {
            int lastRound = games.lastRound(id);
            int firstOpen = games.firstOpenRound(id);
            int current = round != null ? round : (firstOpen > 0 ? firstOpen : lastRound);
            current = Math.max(1, Math.min(current, Math.max(lastRound, 1)));

            model.addAttribute("tables", conferenceTables(season));
            model.addAttribute("standings", regularSeason.standings(id));
            model.addAttribute("round", current);
            model.addAttribute("nextRound", firstOpen);
            model.addAttribute("lastRound", lastRound);
            model.addAttribute("roundGames", games.findRound(id, current));
            long total = games.countBySeasonId(id);
            model.addAttribute("totalGames", total);
            model.addAttribute("playedGames", total - games.countBySeasonIdAndStatus(id, GameStatus.SCHEDULED));
            if (season.getStatus() == SeasonStatus.COMPLETED) {
                model.addAttribute("podium", postseason.view(id)); // champion, runner-up, third and fourth place
            }

            if (game != null) {
                Game g = games.findDetail(game).orElseThrow(() -> new NotFound("Game " + game));
                if (!g.getSeason().getId().equals(id) || !g.isPlayed()) {
                    throw new NotFound("Game " + game);
                }
                MatchService.Detail detail = matchService.replay(g.getHomeTeam(), g.getAwayTeam(), g.getReferee(),
                        g.getSeed(), season.getMeta(), g.getHomeScore(), g.getAwayScore(), g.getOvertimes());
                model.addAttribute("detail", detail);
                model.addAttribute("detailMissing", detail == null);
                model.addAttribute("detailGameId", g.getId());
            }
        }
        return "seasons/show";
    }

    /** Per conference table, best first; each row says whether it is in the playoffs, the Play-In or out. */
    private Map<String, List<StandingRow>> conferenceTables(Season season) {
        PostseasonPlanner.Format format = PostseasonPlanner.formatFor(SeasonService.teamsPerConference(season.getTeamCount()));
        boolean showTiers = season.getStatus() != SeasonStatus.SETUP && season.getStatus() != SeasonStatus.ACTIVE;
        Map<String, List<StandingRow>> tables = new LinkedHashMap<>();
        regularSeason.conferenceStandings(season.getId()).forEach((conference, rows) -> {
            List<StandingRow> list = new ArrayList<>();
            for (int i = 0; i < rows.size(); i++) {
                String tier = showTiers ? PostseasonPlanner.tierOf(i + 1, format).name() : "NONE";
                list.add(new StandingRow(i + 1, rows.get(i), tier));
            }
            tables.put(conference.getLabel(), list);
        });
        return tables;
    }

    /** Old detail URL: the detail now lives on the season page. */
    @GetMapping("/{id}/games/{gameId}")
    public String game(@PathVariable Long id, @PathVariable Long gameId) {
        Game game = games.findDetail(gameId).orElseThrow(() -> new NotFound("Game " + gameId));
        if (!game.getSeason().getId().equals(id)) {
            throw new NotFound("Game " + gameId);
        }
        return "redirect:/seasons/" + id + "?round=" + game.getRoundNo() + "&game=" + gameId + "#game-detail";
    }

    /** Hover preview of a played game (an HTML fragment, replayed from the stored seed). */
    @GetMapping("/{id}/games/{gameId}/preview")
    public String preview(@PathVariable Long id, @PathVariable Long gameId, Model model) {
        Game g = games.findDetail(gameId).orElseThrow(() -> new NotFound("Game " + gameId));
        if (!g.getSeason().getId().equals(id) || !g.isPlayed()) {
            throw new NotFound("Game " + gameId);
        }
        model.addAttribute("detail", matchService.replay(g.getHomeTeam(), g.getAwayTeam(), g.getReferee(), g.getSeed(),
                g.getSeason().getMeta(), g.getHomeScore(), g.getAwayScore(), g.getOvertimes()));
        return "fragments/match-preview :: preview";
    }

    private String simulate(Long id, boolean all, Integer expectedRound, RedirectAttributes flash) {
        if (!seasons.existsById(id)) {
            throw new NotFound("Season " + id);
        }
        try {
            RegularSeasonService.Played played;
            if (all) {
                // one transaction (and one season lock) per round, so a long season never holds one huge transaction
                RegularSeasonService.Played step = regularSeason.simulateNextRound(id, null); // errors surface here
                int total = step.games();
                int last = step.lastRound();
                while (step.games() > 0 && seasons.findById(id).map(Season::getStatus).orElse(null) == SeasonStatus.ACTIVE) {
                    step = regularSeason.simulateNextRound(id, null);
                    total += step.games();
                    last = Math.max(last, step.lastRound());
                }
                played = new RegularSeasonService.Played(last, total);
            } else {
                played = regularSeason.simulateNextRound(id, expectedRound);
            }
            if (played.games() == 0) {
                flash.addFlashAttribute("message", "No games left to play.");
                return "redirect:/seasons/" + id;
            }
            flash.addFlashAttribute("message", "Played " + played.games() + " game(s), up to round " + played.lastRound() + ".");
            return "redirect:/seasons/" + id + "?round=" + played.lastRound();
        } catch (IllegalStateException e) {
            flash.addFlashAttribute("error", e.getMessage());
        } catch (PessimisticLockingFailureException e) {
            flash.addFlashAttribute("error", BUSY);
        } catch (NoSuchElementException e) {
            throw new NotFound("Season " + id);
        }
        return "redirect:/seasons/" + id;
    }

    @PostMapping("/{id}/schedule")
    public String generateSchedule(@PathVariable Long id, RedirectAttributes flash) {
        if (!seasons.existsById(id)) {
            throw new NotFound("Season " + id);
        }
        try {
            int count = regularSeason.generateSchedule(id);
            flash.addFlashAttribute("message", "Schedule generated: " + count + " games.");
        } catch (IllegalStateException e) {
            flash.addFlashAttribute("error", e.getMessage());
        } catch (PessimisticLockingFailureException e) {
            flash.addFlashAttribute("error", BUSY);
        } catch (NoSuchElementException e) {
            throw new NotFound("Season " + id);
        }
        return "redirect:/seasons/" + id;
    }

    /** @param expectedRound the round the page offered as "next"; a stale click is refused (see the service) */
    @PostMapping("/{id}/simulate-round")
    public String simulateRound(@PathVariable Long id, @RequestParam(required = false) Integer expectedRound,
                                RedirectAttributes flash) {
        return simulate(id, false, expectedRound, flash);
    }

    @PostMapping("/{id}/simulate-all")
    public String simulateAll(@PathVariable Long id, RedirectAttributes flash) {
        return simulate(id, true, null, flash);
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes flash) {
        SeasonType type = seasons.findById(id).map(Season::getType).orElse(SeasonType.LEAGUE);
        seasons.deleteById(id); // season_teams, games, series ... go with it (ON DELETE CASCADE)
        flash.addFlashAttribute("message", "Season deleted.");
        return "redirect:/seasons?type=" + type.name();
    }
}
