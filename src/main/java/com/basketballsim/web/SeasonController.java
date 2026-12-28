package com.basketballsim.web;

import com.basketballsim.domain.Game;
import com.basketballsim.domain.Season;
import com.basketballsim.domain.SeasonStatus;
import com.basketballsim.engine.SeasonMeta;
import com.basketballsim.repo.GameRepository;
import com.basketballsim.repo.RefereeRepository;
import com.basketballsim.repo.SeasonRepository;
import com.basketballsim.repo.TeamRepository;
import com.basketballsim.service.MatchService;
import com.basketballsim.service.RegularSeasonService;
import com.basketballsim.service.SeasonService;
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

@Controller
@RequestMapping("/seasons")
public class SeasonController {

    private final SeasonRepository seasons;
    private final TeamRepository teams;
    private final GameRepository games;
    private final RefereeRepository referees;
    private final SeasonService seasonService;
    private final RegularSeasonService regularSeason;
    private final MatchService matchService;

    public SeasonController(SeasonRepository seasons, TeamRepository teams, GameRepository games,
                            RefereeRepository referees, SeasonService seasonService,
                            RegularSeasonService regularSeason, MatchService matchService) {
        this.seasons = seasons;
        this.teams = teams;
        this.games = games;
        this.referees = referees;
        this.seasonService = seasonService;
        this.regularSeason = regularSeason;
        this.matchService = matchService;
    }

    @GetMapping
    public String index(Model model) {
        model.addAttribute("seasons", seasons.findAllByOrderBySeasonNumberDesc());
        return "seasons/index";
    }

    @GetMapping("/new")
    public String create(Model model) {
        long available = teams.count();
        model.addAttribute("available", available);
        model.addAttribute("teamCounts", SeasonService.allowedTeamCounts(available));
        model.addAttribute("groups", SeasonService.GROUPS);
        model.addAttribute("metas", SeasonMeta.values());
        return "seasons/new";
    }

    /** @param meta empty = draw a random meta; an unknown value is rejected with 400 by the enum conversion */
    @PostMapping
    public String store(@RequestParam int teamCount, @RequestParam(required = false) SeasonMeta meta,
                        RedirectAttributes flash) {
        try {
            Season season = seasonService.create(teamCount, meta);
            flash.addFlashAttribute("message", season.getName() + " created.");
            return "redirect:/seasons/" + season.getId();
        } catch (IllegalArgumentException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/seasons/new";
        }
    }

    /** @param round round to list (default: the first round with unplayed games, or the last round when done) */
    @GetMapping("/{id}")
    public String show(@PathVariable Long id, @RequestParam(required = false) Integer round, Model model) {
        Season season = seasons.findById(id).orElseThrow(() -> new NotFound("Season " + id));
        model.addAttribute("season", season);
        model.addAttribute("groups", seasonService.groupedTeams(id));
        model.addAttribute("refereeCount", referees.count());

        if (season.getStatus() != SeasonStatus.SETUP) {
            int lastRound = games.lastRound(id);
            int firstOpen = games.firstOpenRound(id);
            int current = round != null ? round : (firstOpen > 0 ? firstOpen : lastRound);
            current = Math.max(1, Math.min(current, Math.max(lastRound, 1)));

            model.addAttribute("standings", regularSeason.standings(id));
            model.addAttribute("round", current);
            model.addAttribute("nextRound", firstOpen);
            model.addAttribute("lastRound", lastRound);
            model.addAttribute("roundGames", games.findRound(id, current));
            long total = games.countBySeasonId(id);
            model.addAttribute("totalGames", total);
            model.addAttribute("playedGames", total - games.countBySeasonIdAndStatus(id, com.basketballsim.domain.GameStatus.SCHEDULED));
        }
        return "seasons/show";
    }

    private static final String BUSY = "The season is busy with another request, try again in a moment.";

    @PostMapping("/{id}/schedule")
    public String generateSchedule(@PathVariable Long id, RedirectAttributes flash) {
        requireSeason(id);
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
        requireSeason(id);
        try {
            RegularSeasonService.Played played = regularSeason.simulateNextRound(id, expectedRound);
            return afterSimulation(id, played, flash);
        } catch (IllegalStateException e) {
            flash.addFlashAttribute("error", e.getMessage());
        } catch (PessimisticLockingFailureException e) {
            flash.addFlashAttribute("error", BUSY);
        } catch (NoSuchElementException e) {
            throw new NotFound("Season " + id);
        }
        return "redirect:/seasons/" + id;
    }

    @PostMapping("/{id}/simulate-all")
    public String simulateAll(@PathVariable Long id, RedirectAttributes flash) {
        requireSeason(id);
        try {
            return afterSimulation(id, regularSeason.simulateAll(id), flash);
        } catch (IllegalStateException e) {
            flash.addFlashAttribute("error", e.getMessage());
        } catch (PessimisticLockingFailureException e) {
            flash.addFlashAttribute("error", BUSY);
        } catch (NoSuchElementException e) {
            throw new NotFound("Season " + id);
        }
        return "redirect:/seasons/" + id;
    }

    private String afterSimulation(Long id, RegularSeasonService.Played played, RedirectAttributes flash) {
        if (played.games() == 0) {
            flash.addFlashAttribute("message", "No games left to play.");
            return "redirect:/seasons/" + id;
        }
        flash.addFlashAttribute("message", "Played " + played.games() + " game(s), up to round " + played.lastRound() + ".");
        return "redirect:/seasons/" + id + "?round=" + played.lastRound();
    }

    /**
     * Detail of a played game: the match is replayed from its stored seed and referee (deterministic), so quarter
     * scores and the box score need no storage. If the teams' ratings were edited since, the replay differs from the
     * stored score and the detail is refused rather than shown wrong.
     */
    @GetMapping("/{id}/games/{gameId}")
    public String game(@PathVariable Long id, @PathVariable Long gameId, Model model, RedirectAttributes flash) {
        Game game = games.findDetail(gameId).orElseThrow(() -> new NotFound("Game " + gameId));
        if (!game.getSeason().getId().equals(id)) {
            throw new NotFound("Game " + gameId);
        }
        if (!game.isPlayed()) {
            flash.addFlashAttribute("error", "This game has not been played yet.");
            return "redirect:/seasons/" + id + "?round=" + game.getRoundNo();
        }
        MatchService.Played replay = matchService.simulate(
                game.getHomeTeam(), game.getAwayTeam(), game.getReferee().getId(), game.getSeed(),
                game.getSeason().getMeta());
        if (replay.result().getHomeScore() != game.getHomeScore()
                || replay.result().getAwayScore() != game.getAwayScore()
                || replay.result().getOvertimes() != game.getOvertimes()) {
            flash.addFlashAttribute("error",
                    "A team's ratings, the referee's stats or a rivalry changed after this game was played, "
                            + "so its detail can no longer be shown.");
            return "redirect:/seasons/" + id + "?round=" + game.getRoundNo();
        }
        model.addAttribute("result", replay.result());
        model.addAttribute("referee", replay.referee());
        model.addAttribute("rivalryIntensity", replay.rivalryIntensity());
        model.addAttribute("home", game.getHomeTeam());
        model.addAttribute("away", game.getAwayTeam());
        model.addAttribute("meta", game.getSeason().getMeta());
        model.addAttribute("backUrl", "/seasons/" + id + "?round=" + game.getRoundNo());
        return "matches/result";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes flash) {
        seasons.deleteById(id); // season_teams and games rows go with it (ON DELETE CASCADE)
        flash.addFlashAttribute("message", "Season deleted.");
        return "redirect:/seasons";
    }

    private void requireSeason(Long id) {
        if (!seasons.existsById(id)) {
            throw new NotFound("Season " + id);
        }
    }
}
