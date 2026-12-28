package com.basketballsim.web;

import com.basketballsim.domain.Team;
import com.basketballsim.engine.SeasonMeta;
import com.basketballsim.repo.RefereeRepository;
import com.basketballsim.repo.TeamRepository;
import com.basketballsim.service.MatchService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** One-off matches between any two teams: shows the engine working before seasons have fixtures. */
@Controller
@RequestMapping("/matches")
public class MatchController {

    private final TeamRepository teams;
    private final RefereeRepository referees;
    private final MatchService matchService;

    public MatchController(TeamRepository teams, RefereeRepository referees, MatchService matchService) {
        this.teams = teams;
        this.referees = referees;
        this.matchService = matchService;
    }

    @GetMapping("/quick")
    public String form(Model model) {
        fillForm(model);
        return "matches/quick";
    }

    @PostMapping("/quick")
    public String play(@RequestParam Long homeId, @RequestParam Long awayId,
                       @RequestParam(required = false) Long refereeId,
                       @RequestParam(required = false) Long seed,
                       @RequestParam(required = false) SeasonMeta meta,
                       Model model, RedirectAttributes flash) {
        if (homeId.equals(awayId)) {
            flash.addFlashAttribute("error", "Pick two different teams.");
            return "redirect:/matches/quick";
        }
        Team home = teams.findById(homeId).orElseThrow(() -> new NotFound("Team " + homeId));
        Team away = teams.findById(awayId).orElseThrow(() -> new NotFound("Team " + awayId));

        MatchService.Played played = matchService.simulate(home, away, refereeId, seed, meta);
        model.addAttribute("result", played.result());
        model.addAttribute("meta", meta != null ? meta : SeasonMeta.BALANCED);
        model.addAttribute("referee", played.referee());
        model.addAttribute("rivalryIntensity", played.rivalryIntensity());
        model.addAttribute("home", home);
        model.addAttribute("away", away);
        return "matches/result";
    }

    private void fillForm(Model model) {
        model.addAttribute("teams", teams.findAllByOrderByNameAsc());
        model.addAttribute("referees", referees.findAllByOrderByNameAsc());
        model.addAttribute("metas", SeasonMeta.values());
    }
}
