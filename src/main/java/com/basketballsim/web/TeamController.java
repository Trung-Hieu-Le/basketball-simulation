package com.basketballsim.web;

import com.basketballsim.domain.Region;
import com.basketballsim.domain.Team;
import com.basketballsim.repo.RegionRepository;
import com.basketballsim.repo.TeamRepository;
import com.basketballsim.service.EloRatingService;
import jakarta.validation.Valid;
import java.time.LocalDateTime;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/teams")
public class TeamController {

    private final TeamRepository teams;
    private final RegionRepository regions;
    private final EloRatingService elo;

    public TeamController(TeamRepository teams, RegionRepository regions, EloRatingService elo) {
        this.teams = teams;
        this.regions = regions;
        this.elo = elo;
    }

    /** @param show_deleted 1 = list only the deleted teams (each with a Restore button) */
    @GetMapping
    public String index(@RequestParam(name = "show_deleted", required = false) String showDeleted, Model model) {
        boolean deleted = showDeleted != null && !showDeleted.isBlank() && !"0".equals(showDeleted);
        model.addAttribute("showDeleted", deleted);
        model.addAttribute("teams", deleted ? teams.findAllByDeletedAtIsNotNullOrderByNameAsc()
                : teams.findAllByDeletedAtIsNullOrderByNameAsc());
        return "teams/index";
    }

    /** Back to {@link EloRatingService#DEFAULT_ELO} for every team, like football-simulation. */
    @PostMapping("/reset-elo")
    public String resetElo(RedirectAttributes flash) {
        elo.resetAll();
        flash.addFlashAttribute("message", "All team ELO ratings reset to " + EloRatingService.DEFAULT_ELO + "!");
        return "redirect:/teams";
    }

    @PostMapping("/{id}/restore")
    public String restore(@PathVariable Long id, RedirectAttributes flash) {
        Team team = teams.findById(id).orElseThrow(() -> new NotFound("Team " + id));
        team.setDeletedAt(null);
        teams.save(team);
        flash.addFlashAttribute("message", "Team restored.");
        return "redirect:/teams?show_deleted=1";
    }

    @GetMapping("/new")
    public String create(Model model) {
        model.addAttribute("form", new TeamForm());
        return formView(model, null);
    }

    @PostMapping
    public String store(@Valid @ModelAttribute("form") TeamForm form, BindingResult errors,
                        Model model, RedirectAttributes flash) {
        String wanted = form.getName() == null ? "" : form.getName().trim();
        if (teams.existsByNameIgnoreCase(wanted)) {
            boolean deleted = teams.findByNameIgnoreCase(wanted).map(Team::isDeleted).orElse(false);
            errors.rejectValue("name", "duplicate", deleted
                    ? "A deleted team has this name: restore it from the Show deleted list instead"
                    : "A team with this name already exists");
        }
        if (errors.hasErrors()) {
            return formView(model, null);
        }
        Team team = new Team();
        form.applyTo(team);
        team.setRegion(regionOrNull(form.getRegionId()));
        teams.save(team);
        flash.addFlashAttribute("message", "Team created.");
        return "redirect:/teams";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        Team team = teams.findById(id).orElseThrow(() -> new NotFound("Team " + id));
        model.addAttribute("form", TeamForm.from(team));
        return formView(model, id);
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") TeamForm form,
                         BindingResult errors, Model model, RedirectAttributes flash) {
        Team team = teams.findById(id).orElseThrow(() -> new NotFound("Team " + id));
        if (form.getName() != null && teams.existsByNameIgnoreCaseAndIdNot(form.getName().trim(), id)) {
            errors.rejectValue("name", "duplicate", "A team with this name already exists");
        }
        if (errors.hasErrors()) {
            return formView(model, id);
        }
        form.applyTo(team);
        team.setRegion(regionOrNull(form.getRegionId()));
        teams.save(team);
        flash.addFlashAttribute("message", "Team updated.");
        return "redirect:/teams";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes flash) {
        Team team = teams.findById(id).orElseThrow(() -> new NotFound("Team " + id));
        team.setDeletedAt(LocalDateTime.now()); // soft delete: history keeps showing the team
        teams.save(team);
        flash.addFlashAttribute("message", "Team deleted. It can be restored from the Show deleted list.");
        return "redirect:/teams";
    }

    private String formView(Model model, Long id) {
        model.addAttribute("regions", regions.findAllByOrderByNameAsc());
        model.addAttribute("teamId", id);
        return "teams/form";
    }

    private Region regionOrNull(Long regionId) {
        return regionId == null ? null : regions.findById(regionId).orElse(null);
    }
}
