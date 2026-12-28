package com.basketballsim.web;

import com.basketballsim.domain.CupGame;
import com.basketballsim.domain.CupStatus;
import com.basketballsim.domain.Season;
import com.basketballsim.domain.SeasonStatus;
import com.basketballsim.repo.CupGameRepository;
import com.basketballsim.repo.SeasonRepository;
import com.basketballsim.service.CupPlanner;
import com.basketballsim.service.CupService;
import com.basketballsim.service.MatchService;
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

/** NBA Cup of a season: group stage per division, then a single-game knockout. */
@Controller
@RequestMapping("/seasons/{id}")
public class CupController {

    private static final String BUSY = "The season is busy with another request, try again in a moment.";

    private final SeasonRepository seasons;
    private final CupGameRepository cupGames;
    private final CupService cup;
    private final MatchService matchService;

    public CupController(SeasonRepository seasons, CupGameRepository cupGames, CupService cup,
                         MatchService matchService) {
        this.seasons = seasons;
        this.cupGames = cupGames;
        this.cup = cup;
        this.matchService = matchService;
    }

    /** @param round group-stage round to list (default: the first round with unplayed games, else the last) */
    @GetMapping("/cup")
    public String show(@PathVariable Long id, @RequestParam(required = false) Integer round, Model model,
                       RedirectAttributes flash) {
        Season season = seasons.findById(id).orElseThrow(() -> new NotFound("Season " + id));
        if (season.getStatus() == SeasonStatus.SETUP) {
            flash.addFlashAttribute("error", "Generate the season's schedule before using the cup.");
            return "redirect:/seasons/" + id;
        }
        model.addAttribute("season", season);
        model.addAttribute("available", CupPlanner.isAvailable(season.getTeamCount()));
        model.addAttribute("view", cup.view(id));

        if (season.getCupStatus() != CupStatus.NOT_STARTED) {
            int last = cupGames.lastRound(id);
            int firstOpen = cupGames.firstOpenRound(id);
            int current = round != null ? round : (firstOpen > 0 ? firstOpen : last);
            current = Math.max(1, Math.min(current, Math.max(last, 1)));
            model.addAttribute("round", current);
            model.addAttribute("lastRound", last);
            model.addAttribute("roundGames",
                    cupGames.findBySeasonIdAndRoundNoOrderByConferenceAscDivisionAscIdAsc(id, current));
        }
        return "seasons/cup";
    }

    @PostMapping("/cup/start")
    public String start(@PathVariable Long id, RedirectAttributes flash) {
        requireSeason(id);
        try {
            cup.start(id);
            flash.addFlashAttribute("message", "NBA Cup started: group stage.");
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

    /** Detail of a played group game, replayed from its stored seed and referee. */
    @GetMapping("/cup-games/{gameId}")
    public String game(@PathVariable Long id, @PathVariable Long gameId, Model model, RedirectAttributes flash) {
        CupGame game = cupGames.findById(gameId).orElseThrow(() -> new NotFound("Cup game " + gameId));
        if (!game.getSeason().getId().equals(id)) {
            throw new NotFound("Cup game " + gameId);
        }
        String back = "/seasons/" + id + "/cup?round=" + game.getRoundNo();
        if (!game.isPlayed()) {
            flash.addFlashAttribute("error", "This game has not been played yet.");
            return "redirect:" + back;
        }
        MatchService.Played replay = matchService.simulate(
                game.getHomeTeam(), game.getAwayTeam(), game.getReferee().getId(), game.getSeed(),
                game.getSeason().getMeta());
        if (replay.result().getHomeScore() != game.getHomeScore()
                || replay.result().getAwayScore() != game.getAwayScore()
                || replay.result().getOvertimes() != game.getOvertimes()) {
            flash.addFlashAttribute("error", "A team's ratings, the referee's stats or a rivalry changed after this game was "
                    + "played, so its detail can no longer be shown.");
            return "redirect:" + back;
        }
        model.addAttribute("result", replay.result());
        model.addAttribute("referee", replay.referee());
        model.addAttribute("rivalryIntensity", replay.rivalryIntensity());
        model.addAttribute("home", game.getHomeTeam());
        model.addAttribute("away", game.getAwayTeam());
        model.addAttribute("meta", game.getSeason().getMeta());
        model.addAttribute("backUrl", back);
        return "matches/result";
    }

    private void requireSeason(Long id) {
        if (!seasons.existsById(id)) {
            throw new NotFound("Season " + id);
        }
    }
}
