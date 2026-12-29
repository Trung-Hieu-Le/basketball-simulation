package com.basketballsim.web;

import com.basketballsim.domain.Season;
import com.basketballsim.domain.SeasonType;
import com.basketballsim.repo.RefereeRepository;
import com.basketballsim.repo.SeasonRepository;
import com.basketballsim.repo.SeasonTeamRepository;
import com.basketballsim.domain.SeasonTeam;
import java.util.Comparator;
import java.util.List;
import com.basketballsim.service.RegionService;
import com.basketballsim.service.SeasonService;
import java.util.NoSuchElementException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** A region season: optional Play-In, then a double-elimination bracket (Winner bracket + Lower bracket). */
@Controller
@RequestMapping("/seasons/{id}/region")
public class RegionSeasonController {

    private static final String BUSY = "The season is busy with another request, try again in a moment.";

    private final SeasonRepository seasons;
    private final SeasonTeamRepository seasonTeams;
    private final RefereeRepository referees;
    private final RegionService region;

    public RegionSeasonController(SeasonRepository seasons, SeasonTeamRepository seasonTeams,
                                  RefereeRepository referees, RegionService region) {
        this.seasons = seasons;
        this.seasonTeams = seasonTeams;
        this.referees = referees;
        this.region = region;
    }

    @GetMapping
    public String show(@PathVariable Long id, Model model) {
        Season season = seasons.findById(id).orElseThrow(() -> new NotFound("Season " + id));
        if (season.getType() != SeasonType.REGION) {
            return "redirect:/seasons/" + id;
        }
        model.addAttribute("season", season);
        model.addAttribute("refereeCount", referees.countByDeletedAtIsNull());
        List<SeasonTeam> seeded = seasonTeams.findBySeasonId(id).stream()
                .sorted(Comparator.comparingInt(SeasonTeam::getSeed)).toList();
        model.addAttribute("seeded", seeded);
        model.addAttribute("view", region.view(id));
        model.addAttribute("playBase", "/seasons/" + id + "/region/series");
        return "seasons/region";
    }

    @PostMapping("/start")
    public String start(@PathVariable Long id, RedirectAttributes flash) {
        requireSeason(id);
        try {
            region.start(id);
            flash.addFlashAttribute("message", "Region season started.");
        } catch (IllegalStateException e) {
            flash.addFlashAttribute("error", e.getMessage());
        } catch (PessimisticLockingFailureException e) {
            flash.addFlashAttribute("error", BUSY);
        } catch (NoSuchElementException e) {
            throw new NotFound("Season " + id);
        }
        return "redirect:/seasons/" + id + "/region";
    }

    @PostMapping("/simulate-round")
    public String simulateRound(@PathVariable Long id, RedirectAttributes flash) {
        return simulate(id, null, flash);
    }

    /** Plays one game of the bracket; there is deliberately no "simulate all" for a knockout bracket. */
    @PostMapping("/series/{seriesId}/play")
    public String playSeries(@PathVariable Long id, @PathVariable Long seriesId, RedirectAttributes flash) {
        return simulate(id, seriesId, flash);
    }

    private String simulate(Long id, Long seriesId, RedirectAttributes flash) {
        requireSeason(id);
        try {
            RegionService.Played played = seriesId != null ? region.playSeries(id, seriesId) : region.simulateNextRound(id);
            flash.addFlashAttribute("message", "Played " + played.games() + " game(s).");
        } catch (IllegalStateException e) {
            flash.addFlashAttribute("error", e.getMessage());
        } catch (PessimisticLockingFailureException e) {
            flash.addFlashAttribute("error", BUSY);
        } catch (NoSuchElementException e) {
            throw new NotFound("Season " + id);
        }
        return "redirect:/seasons/" + id + "/region";
    }

    private void requireSeason(Long id) {
        if (!seasons.existsById(id)) {
            throw new NotFound("Season " + id);
        }
    }
}
