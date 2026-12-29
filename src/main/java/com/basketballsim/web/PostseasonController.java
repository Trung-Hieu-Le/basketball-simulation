package com.basketballsim.web;

import com.basketballsim.domain.Season;
import com.basketballsim.domain.SeasonStatus;
import com.basketballsim.domain.SeasonType;
import com.basketballsim.domain.Series;
import com.basketballsim.domain.SeriesPhase;
import com.basketballsim.domain.SeriesGame;
import com.basketballsim.repo.SeasonRepository;
import com.basketballsim.repo.SeriesGameRepository;
import com.basketballsim.repo.SeriesRepository;
import com.basketballsim.service.MatchService;
import com.basketballsim.service.PostseasonService;
import com.basketballsim.service.RegionService;
import java.util.List;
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

/** Play-In and Playoffs of a league season, and the page of one series (also used by the Cup knockout). */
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
        if (season.getType() == SeasonType.CUP) {
            return "redirect:/seasons/" + id + "/cup";
        }
        if (season.getType() == SeasonType.REGION) {
            return "redirect:/seasons/" + id + "/region";
        }
        if (status == SeasonStatus.SETUP || status == SeasonStatus.ACTIVE) {
            flash.addFlashAttribute("error", "Finish the regular season first.");
            return "redirect:/seasons/" + id;
        }
        model.addAttribute("season", season);
        model.addAttribute("view", postseason.view(id));
        model.addAttribute("playBase", "/seasons/" + id + "/postseason/series");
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
        return simulate(id, null, flash);
    }

    /** Plays one Play-In / Playoffs series; there is deliberately no "simulate all" for knockout stages. */
    @PostMapping("/postseason/series/{seriesId}/play")
    public String playSeries(@PathVariable Long id, @PathVariable Long seriesId, RedirectAttributes flash) {
        return simulate(id, seriesId, flash);
    }

    /** @param seriesId the series to play, or null to play the next round */
    private String simulate(Long id, Long seriesId, RedirectAttributes flash) {
        requireSeason(id);
        try {
            PostseasonService.Played played = seriesId != null
                    ? postseason.playSeries(id, seriesId) : postseason.simulateNextRound(id);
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

    /**
     * Series header, its games, and (with {@code ?game=}) the detail of one game right below, replayed from the
     * stored seed and referee. Works for Play-In, Playoffs, Cup knockout and the third-place game.
     */
    @GetMapping("/series/{seriesId}")
    public String series(@PathVariable Long id, @PathVariable Long seriesId,
                         @RequestParam(required = false) Long game, Model model) {
        Series series = seriesRepo.findById(seriesId).orElseThrow(() -> new NotFound("Series " + seriesId));
        if (!series.getSeason().getId().equals(id) || !series.isReady()) {
            throw new NotFound("Series " + seriesId); // a series still waiting for its teams has no page
        }
        List<SeriesGame> played = seriesGames.findBySeriesIdOrderByGameNoAsc(seriesId);
        model.addAttribute("season", series.getSeason());
        model.addAttribute("series", series);
        model.addAttribute("games", played);
        if (series.getPhase() == SeriesPhase.REGION) {
            model.addAttribute("regionLabel", RegionService.labelOf(series));
        }
        if (game != null) {
            SeriesGame g = played.stream().filter(x -> x.getId().equals(game)).findFirst()
                    .orElseThrow(() -> new NotFound("Game " + game));
            MatchService.Detail detail = matchService.replay(g.getHomeTeam(), g.getAwayTeam(), g.getReferee(), g.getSeed(),
                    series.getSeason().getMeta(), g.getHomeScore(), g.getAwayScore(), g.getOvertimes());
            model.addAttribute("detail", detail);
            model.addAttribute("detailMissing", detail == null);
            model.addAttribute("detailGameId", g.getId());
        }
        return "seasons/series";
    }

    /** Old detail URL: the detail now lives on the series page. */
    @GetMapping("/series-games/{gameId}")
    public String game(@PathVariable Long id, @PathVariable Long gameId) {
        SeriesGame game = seriesGames.findById(gameId).orElseThrow(() -> new NotFound("Game " + gameId));
        if (!game.getSeries().getSeason().getId().equals(id)) {
            throw new NotFound("Game " + gameId);
        }
        return "redirect:/seasons/" + id + "/series/" + game.getSeries().getId() + "?game=" + gameId + "#game-detail";
    }

    /** Hover preview of a played series game (HTML fragment). */
    @GetMapping("/series-games/{gameId}/preview")
    public String preview(@PathVariable Long id, @PathVariable Long gameId, Model model) {
        SeriesGame g = seriesGames.findById(gameId).orElseThrow(() -> new NotFound("Game " + gameId));
        Series series = g.getSeries();
        if (!series.getSeason().getId().equals(id) || !g.isPlayed()) {
            throw new NotFound("Game " + gameId);
        }
        model.addAttribute("detail", matchService.replay(g.getHomeTeam(), g.getAwayTeam(), g.getReferee(), g.getSeed(),
                series.getSeason().getMeta(), g.getHomeScore(), g.getAwayScore(), g.getOvertimes()));
        return "fragments/match-preview :: preview";
    }

    private void requireSeason(Long id) {
        if (!seasons.existsById(id)) {
            throw new NotFound("Season " + id);
        }
    }
}
