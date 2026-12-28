package com.basketballsim.web;

import com.basketballsim.repo.RefereeRepository;
import com.basketballsim.repo.RegionRepository;
import com.basketballsim.repo.SeasonRepository;
import com.basketballsim.repo.TeamRepository;
import com.basketballsim.domain.Team;
import java.util.Comparator;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private static final int TOP_ELO = 10;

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
        model.addAttribute("teamCount", teams.countByDeletedAtIsNull());
        model.addAttribute("regionCount", regions.count());
        model.addAttribute("refereeCount", referees.countByDeletedAtIsNull());
        model.addAttribute("seasonCount", seasons.count());
        model.addAttribute("topElo", teams.findAllByDeletedAtIsNullOrderByNameAsc().stream()
                .sorted(Comparator.comparingInt(Team::getElo).reversed().thenComparing(Team::getName))
                .limit(TOP_ELO).toList());
        return "home";
    }
}
