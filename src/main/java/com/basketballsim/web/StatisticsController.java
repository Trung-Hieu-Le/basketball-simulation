package com.basketballsim.web;

import com.basketballsim.domain.SeasonType;
import com.basketballsim.service.StatisticsService;
import java.util.NoSuchElementException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/statistics")
public class StatisticsController {

    private final StatisticsService statistics;

    public StatisticsController(StatisticsService statistics) {
        this.statistics = statistics;
    }

    /** @param type league or cup; empty = every type (League and Cup results are shown side by side, never summed) */
    @GetMapping
    public String index(@RequestParam(required = false) String type, Model model) {
        SeasonType t = type == null || type.isBlank() ? null : SeasonType.parseOrDefault(type);
        model.addAttribute("overview", statistics.overview(t));
        if (t == null && statistics.hasSeasons(SeasonType.REGION)) {
            // the "all types" page keeps Region in its own section: its games are never summed with League/Cup
            StatisticsService.Overview region = statistics.overview(SeasonType.REGION);
            model.addAttribute("regionOverview", region);
            model.addAttribute("regionTeams", region.teams().stream().filter(r -> r.games() > 0).toList());
        }
        return "statistics/index";
    }

    @GetMapping("/seasons/{id}")
    public String season(@PathVariable Long id, Model model) {
        try {
            model.addAttribute("stats", statistics.season(id));
        } catch (NoSuchElementException e) {
            throw new NotFound(e.getMessage());
        }
        return "statistics/season";
    }

    @GetMapping("/head-to-head")
    public String headToHead(@RequestParam(required = false) Long a, @RequestParam(required = false) Long b,
                             Model model) {
        model.addAttribute("teams", statistics.allTeams());
        model.addAttribute("a", a);
        model.addAttribute("b", b);
        if (a != null && b != null) {
            try {
                model.addAttribute("result", statistics.headToHead(a, b));
            } catch (IllegalArgumentException e) {
                model.addAttribute("error", e.getMessage());
            } catch (NoSuchElementException e) {
                throw new NotFound(e.getMessage());
            }
        }
        return "statistics/head-to-head";
    }
}
