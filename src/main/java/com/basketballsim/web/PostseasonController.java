package com.basketballsim.web;

import com.basketballsim.domain.Season;
import com.basketballsim.domain.SeasonStatus;
import com.basketballsim.domain.Series;
import com.basketballsim.domain.SeriesGame;
import com.basketballsim.repo.SeasonRepository;
import com.basketballsim.repo.SeriesGameRepository;
import com.basketballsim.repo.SeriesRepository;
import com.basketballsim.service.MatchService;
import com.basketballsim.service.PostseasonService;
import java.util.NoSuchElementException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Play-In and Playoffs of a season. */
@Controller
@RequestMapping("/seasons/{id}")
public class PostseasonController {

    private static final String BUSY = "The season is busy with another request, try again in a moment.";

    private final SeasonRepository seasons;
    private final SeriesRepository seriesRepo;
    private final SeriesGameRepository seriesGames;
    private final PostseasonService postseason;
    private final MatchService matchService;

    public PostseasonController(SeasonRepository seasons, SeriesRepository seriesRepo,
                                SeriesGameRepository seriesGames, PostseasonService postseason,
                                MatchService matchService) {
        this.seasons = seasons;
        this.seriesRepo = seriesRepo;
        this.seriesGames = seriesGames;
        this.postseason = postseason;
        this.matchService = matchService;
    }

    @GetMapping("/postseason")
    public String show(@PathVariable Long id, Model model, RedirectAttributes flash) {
        Season season = seasons.findById(id).orElseThrow(() -> new NotFound("Season " + id));
        SeasonStatus status = season.getStatus();
        if (status == SeasonStatus.SETUP || status == SeasonStatus.ACTIVE) {
            flash.addFlashAttribute("error", "Finish the regular season first.");
            return "redirect:/seasons/" + id;
        }
        PostseasonService.View view = postseason.view(id);
        model.addAttribute("season", season);
        model.addAttribute("view", view);
        return "seasons/postseason";
    }

    @PostMapping("/postseason/start")
    public String start(@PathVariable Long id, RedirectAttributes flash) {
        requireSeason(id);
        try {
            postseason.start(id);
            flash.addFlashAttribute("message", "Postseason started.");
        } catch (IllegalStateException e) {
            flash.addFlashAttribute("error", e.getMessage());
        } catch (PessimisticLockingFailureException e) {
            flash.addFlashAttribute("error", BUSY);
        } catch (NoSuchElementException e) {
            throw new NotFound("Season " + id);
        }
        return "redirect:/seasons/" + id + "/postseason";
    }

    @PostMapping("/postseason/simulate-round")
    public String simulateRound(@PathVariable Long id, RedirectAttributes flash) {
        return simulate(id, false, flash);
    }

    @PostMapping("/postseason/simulate-all")
    public String simulateAll(@PathVariable Long id, RedirectAttributes flash) {
        return simulate(id, true, flash);
    }

    private String simulate(Long id, boolean all, RedirectAttributes flash) {
        requireSeason(id);
        try {
            PostseasonService.Played played = all ? postseason.simulateAll(id) : postseason.simulateNextRound(id);
            flash.addFlashAttribute("message", "Played " + played.series() + " series (" + played.games() + " games).");
        } catch (IllegalStateException e) {
            flash.addFlashAttribute("error", e.getMessage());
        } catch (PessimisticLockingFailureException e) {
            flash.addFlashAttribute("error", BUSY);
        } catch (NoSuchElementException e) {
            throw new NotFound("Season " + id);
        }
        return "redirect:/seasons/" + id + "/postseason";
    }

    @GetMapping("/series/{seriesId}")
    public String series(@PathVariable Long id, @PathVariable Long seriesId, Model model) {
        Series series = seriesRepo.findById(seriesId).orElseThrow(() -> new NotFound("Series " + seriesId));
        if (!series.getSeason().getId().equals(id) || !series.isReady()) {
            throw new NotFound("Series " + seriesId); // a series still waiting for its teams has no page
        }
        model.addAttribute("season", series.getSeason());
        model.addAttribute("series", series);
        model.addAttribute("games", seriesGames.findBySeriesIdOrderByGameNoAsc(seriesId));
        return "seasons/series";
    }

    /** Detail of one series game: replayed from its stored seed and referee (see SeasonController.game). */
    @GetMapping("/series-games/{gameId}")
    public String game(@PathVariable Long id, @PathVariable Long gameId, Model model, RedirectAttributes flash) {
        SeriesGame game = seriesGames.findById(gameId).orElseThrow(() -> new NotFound("Game " + gameId));
        Series series = game.getSeries();
        if (!series.getSeason().getId().equals(id)) {
            throw new NotFound("Game " + gameId);
        }
        String back = "/seasons/" + id + "/series/" + series.getId();
        MatchService.Played replay = matchService.simulate(
                game.getHomeTeam(), game.getAwayTeam(), game.getReferee().getId(), game.getSeed(),
                series.getSeason().getMeta());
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
        model.addAttribute("meta", series.getSeason().getMeta());
        model.addAttribute("backUrl", back);
        return "matches/result";
    }

    private void requireSeason(Long id) {
        if (!seasons.existsById(id)) {
            throw new NotFound("Season " + id);
        }
    }
}
