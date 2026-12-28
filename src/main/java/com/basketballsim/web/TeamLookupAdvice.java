package com.basketballsim.web;

import com.basketballsim.domain.Team;
import com.basketballsim.repo.TeamRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Gives the pages that print team names the full {@link Team} (colours, shirt type) so they can draw the team
 * badge. Records such as standings rows only carry an id or a name; the page looks the team up here.
 * Team names are unique (uq_teams_name). One query per request, only for the controllers that need it.
 */
@ControllerAdvice(assignableTypes = {SeasonController.class, CupController.class, PostseasonController.class,
        MatchController.class, StatisticsController.class})
public class TeamLookupAdvice {

    private final TeamRepository teams;

    public TeamLookupAdvice(TeamRepository teams) {
        this.teams = teams;
    }

    @ModelAttribute
    public void teamLookups(Model model) {
        List<Team> all = teams.findAll();
        Map<Long, Team> byId = new LinkedHashMap<>();
        Map<String, Team> byName = new LinkedHashMap<>();
        for (Team t : all) {
            byId.put(t.getId(), t);
            byName.put(t.getName(), t);
        }
        model.addAttribute("teamById", byId);
        model.addAttribute("teamByName", byName);
    }
}
