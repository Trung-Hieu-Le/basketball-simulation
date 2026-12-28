package com.basketballsim.web;

import com.basketballsim.domain.Region;
import com.basketballsim.domain.Team;
import com.basketballsim.repo.RegionRepository;
import com.basketballsim.repo.TeamRepository;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/teams")
public class TeamController {

    private final TeamRepository teams;
    private final RegionRepository regions;

    public TeamController(TeamRepository teams, RegionRepository regions) {
        this.teams = teams;
        this.regions = regions;
    }

    @GetMapping
    public String index(Model model) {
        model.addAttribute("teams", teams.findAllByOrderByNameAsc());
        return "teams/index";
    }

    @GetMapping("/new")
    public String create(Model model) {
        model.addAttribute("form", new TeamForm());
        return formView(model, null);
    }

    @PostMapping
    public String store(@Valid @ModelAttribute("form") TeamForm form, BindingResult errors,
                        Model model, RedirectAttributes flash) {
        if (teams.existsByNameIgnoreCase(form.getName() == null ? "" : form.getName().trim())) {
            errors.rejectValue("name", "duplicate", "A team with this name already exists");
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
        try {
            teams.deleteById(id);
            flash.addFlashAttribute("message", "Team deleted.");
        } catch (DataIntegrityViolationException e) {
            flash.addFlashAttribute("error", "This team is part of a season and cannot be deleted.");
        }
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
