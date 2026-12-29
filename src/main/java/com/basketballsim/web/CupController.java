package com.basketballsim.web;

import com.basketballsim.domain.CupGame;
import com.basketballsim.domain.CupStatus;
import com.basketballsim.domain.Season;
import com.basketballsim.domain.SeasonType;
import com.basketballsim.repo.CupGameRepository;
import com.basketballsim.repo.SeasonRepository;
import com.basketballsim.service.CupPlanner;
import com.basketballsim.service.CupService;
import com.basketballsim.service.MatchService;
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

/** A cup season: group stage per division, then a single-game knockout (shares the court bracket with the Playoffs). */
@Controller
@RequestMapping("/seasons/{id}")
public class CupController {

    private static final String BUSY = "The season is busy with another request, try again in a moment.";

    private final SeasonRepository seasons;
    private final CupGameRepository cupGames;
    private final CupService cup;
    private final MatchService matchService;
    private final SeasonService seasonService;

    public CupController(SeasonRepository seasons, CupGameRepository cupGames, CupService cup,
                         MatchService matchService, SeasonService seasonService) {
        this.seasonService = seasonService;
        this.seasons = seasons;
        this.cupGames = cupGames;
        this.cup = cup;
        this.matchService = matchService;
    }

    /**
     * @param round group-stage round to list (default: the first round with unplayed games, else the last)
     * @param game  id of a played group game to show in detail under the table
     */
    @GetMapping("/cup")
    public String show(@PathVariable Long id, @RequestParam(required = false) Integer round,
                       @RequestParam(required = false) Long game, Model model) {
        Season season = seasons.findById(id).orElseThrow(() -> new NotFound("Season " + id));
        if (season.getType() != SeasonType.CUP) {
            return "redirect:/seasons/" + id;
        }
        model.addAttribute("season", season);
        model.addAttribute("available", CupPlanner.isAvailable(season.getTeamCount()));
        model.addAttribute("view", cup.view(id));
        model.addAttribute("playBase", "/seasons/" + id + "/cup/series");
        if (season.getCupStatus() == CupStatus.NOT_STARTED) {
            model.addAttribute("groups", seasonService.groupedTeams(id));
        }

        if (season.getCupStatus() != CupStatus.NOT_STARTED) {
            int last = cupGames.lastRound(id);
            int firstOpen = cupGames.firstOpenRound(id);
            int current = round != null ? round : (firstOpen > 0 ? firstOpen : last);
            current = Math.max(1, Math.min(current, Math.max(last, 1)));
            model.addAttribute("round", current);
            model.addAttribute("lastRound", last);
            model.addAttribute("roundGames",
                    cupGames.findBySeasonIdAndRoundNoOrderByConferenceAscDivisionAscIdAsc(id, current));
            if (game != null) {
                CupGame g = cupGames.findById(game).orElseThrow(() -> new NotFound("Cup game " + game));
                if (!g.getSeason().getId().equals(id) || !g.isPlayed()) {
                    throw new NotFound("Cup game " + game);
                }
                MatchService.Detail detail = matchService.replay(g.getHomeTeam(), g.getAwayTeam(), g.getReferee(),
                        g.getSeed(), season.getMeta(), g.getHomeScore(), g.getAwayScore(), g.getOvertimes());
                model.addAttribute("detail", detail);
                model.addAttribute("detailMissing", detail == null);
                model.addAttribute("detailGameId", g.getId());
            }
        }
        return "seasons/cup";
    }

    @PostMapping("/cup/start")
    public String start(@PathVariable Long id, RedirectAttributes flash) {
        requireSeason(id);
        try {
            cup.start(id);
            flash.addFlashAttribute("message", "Cup started: group stage.");
        } catch (IllegalStateException e) {
            flash.addFlashAttribute("error", e.getMessage());
        } catch (PessimisticLockingFailureException e) {
            flash.addFlashAttribute("error", BUSY);
        } catch (NoSuchElementException e) {
            throw new NotFound("Season " + id);
        }
        return "redirect:/seasons/" + id + "/cup";
    }

    @PostMapping("/cup/simulate-round")
    public String simulateRound(@PathVariable Long id, RedirectAttributes flash) {
        return simulate(id, false, flash);
    }

    @PostMapping("/cup/simulate-all")
    public String simulateAll(@PathVariable Long id, RedirectAttributes flash) {
        return simulate(id, true, flash);
    }

    /** Plays one knockout series; "simulate all" only covers the group stage. */
    @PostMapping("/cup/series/{seriesId}/play")
    public String playSeries(@PathVariable Long id, @PathVariable Long seriesId, RedirectAttributes flash) {
        return simulate(id, seriesId, flash);
    }

    private String simulate(Long id, Long seriesId, RedirectAttributes flash) {
        requireSeason(id);
        try {
            CupService.Played played = cup.playSeries(id, seriesId);
            flash.addFlashAttribute("message", "Played " + played.games() + " game(s).");
        } catch (IllegalStateException e) {
            flash.addFlashAttribute("error", e.getMessage());
        } catch (PessimisticLockingFailureException e) {
            flash.addFlashAttribute("error", BUSY);
        } catch (NoSuchElementException e) {
            throw new NotFound("Season " + id);
        }
        return "redirect:/seasons/" + id + "/cup";
    }

    private String simulate(Long id, boolean all, RedirectAttributes flash) {
        requireSeason(id);
        try {
            CupService.Played played = all ? cup.simulateAll(id) : cup.simulateNextRound(id);
            flash.addFlashAttribute("message", "Played " + played.games() + " game(s).");
        } catch (IllegalStateException e) {
            flash.addFlashAttribute("error", e.getMessage());
        } catch (PessimisticLockingFailureException e) {
            flash.addFlashAttribute("error", BUSY);
        } catch (NoSuchElementException e) {
            throw new NotFound("Season " + id);
        }
        return "redirect:/seasons/" + id + "/cup";
    }

    /** Old detail URL: the detail now lives on the cup page. */
    @GetMapping("/cup-games/{gameId}")
    public String game(@PathVariable Long id, @PathVariable Long gameId) {
        CupGame game = cupGames.findById(gameId).orElseThrow(() -> new NotFound("Cup game " + gameId));
        if (!game.getSeason().getId().equals(id)) {
            throw new NotFound("Cup game " + gameId);
        }
        return "redirect:/seasons/" + id + "/cup?round=" + game.getRoundNo() + "&game=" + gameId + "#game-detail";
    }

    /** Hover preview of a played group game (HTML fragment). */
    @GetMapping("/cup-games/{gameId}/preview")
    public String preview(@PathVariable Long id, @PathVariable Long gameId, Model model) {
        CupGame g = cupGames.findById(gameId).orElseThrow(() -> new NotFound("Cup game " + gameId));
        if (!g.getSeason().getId().equals(id) || !g.isPlayed()) {
            throw new NotFound("Cup game " + gameId);
        }
        model.addAttribute("detail", matchService.replay(g.getHomeTeam(), g.getAwayTeam(), g.getReferee(), g.getSeed(),
                g.getSeason().getMeta(), g.getHomeScore(), g.getAwayScore(), g.getOvertimes()));
        return "fragments/match-preview :: preview";
    }

    private void requireSeason(Long id) {
        if (!seasons.existsById(id)) {
            throw new NotFound("Season " + id);
        }
    }
}
