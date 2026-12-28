package com.basketballsim.web;

import com.basketballsim.service.StatisticsService;
import java.util.NoSuchElementException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/statistics")
public class StatisticsController {

    private final StatisticsService statistics;

    public StatisticsController(StatisticsService statistics) {
        this.statistics = statistics;
    }

    @GetMapping
    public String index(Model model) {
        model.addAttribute("overview", statistics.overview());
        return "statistics/index";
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
