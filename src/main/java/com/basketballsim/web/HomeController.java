package com.basketballsim.web;

import com.basketballsim.repo.RefereeRepository;
import com.basketballsim.repo.RegionRepository;
import com.basketballsim.repo.SeasonRepository;
import com.basketballsim.repo.TeamRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private final TeamRepository teams;
    private final RegionRepository regions;
    private final RefereeRepository referees;
    private final SeasonRepository seasons;

    public HomeController(TeamRepository teams, RegionRepository regions, RefereeRepository referees,
                          SeasonRepository seasons) {
        this.teams = teams;
        this.regions = regions;
        this.referees = referees;
        this.seasons = seasons;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("teamCount", teams.count());
        model.addAttribute("regionCount", regions.count());
        model.addAttribute("refereeCount", referees.count());
        model.addAttribute("seasonCount", seasons.count());
        return "home";
    }
}
