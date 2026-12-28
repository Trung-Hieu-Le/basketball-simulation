package com.basketballsim.web;

import com.basketballsim.domain.Team;
import com.basketballsim.repo.TeamRepository;
import java.util.AbstractMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Gives the pages that print team names the full {@link Team} (colours, shirt type) so they can draw the team
 * badge. Records such as standings rows only carry an id or a name; the page looks the team up here.
 * Team names are unique (uq_teams_name). The maps are LAZY: the teams are read from the database only when a template
 * really calls {@code get(...)}, so pages and fragments that never look a team up (hover previews, redirects) cost no query.
 */
@ControllerAdvice(assignableTypes = {SeasonController.class, CupController.class, PostseasonController.class,
        MatchController.class, StatisticsController.class, RegionSeasonController.class})
public class TeamLookupAdvice {

    private final TeamRepository teams;

    public TeamLookupAdvice(TeamRepository teams) {
        this.teams = teams;
    }

    /** Loads on first use, once per request. */
    static final class LazyTeamMap<K> extends AbstractMap<K, Team> {
        private final Function<Team, K> key;
        private final TeamRepository teams;
        private Map<K, Team> loaded;

        LazyTeamMap(TeamRepository teams, Function<Team, K> key) {
            this.teams = teams;
            this.key = key;
        }

        private Map<K, Team> map() {
            if (loaded == null) {
                loaded = new LinkedHashMap<>();
                for (Team t : teams.findAll()) {
                    loaded.put(key.apply(t), t);
                }
            }
            return loaded;
        }

        @Override
        public Team get(Object k) {
            return map().get(k);
        }

        @Override
        public boolean containsKey(Object k) {
            return map().containsKey(k);
        }

        @Override
        public Set<Entry<K, Team>> entrySet() {
            return map().entrySet();
        }
    }

    @ModelAttribute
    public void teamLookups(Model model) {
        model.addAttribute("teamById", new LazyTeamMap<Long>(teams, Team::getId));
        model.addAttribute("teamByName", new LazyTeamMap<String>(teams, Team::getName));
    }
}
