package com.basketballsim.web;

import com.basketballsim.domain.Rivalry;
import com.basketballsim.repo.RivalryRepository;
import com.basketballsim.repo.TeamRepository;
import com.basketballsim.service.RivalryService;
import jakarta.validation.Valid;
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
@RequestMapping("/rivalries")
public class RivalryController {

    private final RivalryRepository rivalries;
    private final TeamRepository teams;
    private final RivalryService service;

    public RivalryController(RivalryRepository rivalries, TeamRepository teams, RivalryService service) {
        this.rivalries = rivalries;
        this.teams = teams;
        this.service = service;
    }

    @GetMapping
    public String index(Model model) {
        model.addAttribute("rivalries", rivalries.findAllWithTeams());
        return "rivalries/index";
    }

    @GetMapping("/new")
    public String create(Model model) {
        model.addAttribute("rivalry", new RivalryInput());
        return formView(model, null);
    }

    @PostMapping
    public String store(@Valid @ModelAttribute("rivalry") RivalryInput input, BindingResult errors,
                        Model model, RedirectAttributes flash) {
        if (input.getName() != null && rivalries.existsByNameIgnoreCase(input.getName().trim())) {
            errors.rejectValue("name", "duplicate", "A rivalry with this name already exists");
        }
        if (errors.hasErrors()) {
            return formView(model, null);
        }
        service.save(null, input.trimmedName(), input.getIntensity(), input.trimmedDescription(), input.getTeamIds());
        flash.addFlashAttribute("message", "Rivalry created.");
        return "redirect:/rivalries";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        Rivalry rivalry = rivalries.findWithTeams(id).orElseThrow(() -> new NotFound("Rivalry " + id));
        model.addAttribute("rivalry", RivalryInput.from(rivalry));
        return formView(model, id);
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("rivalry") RivalryInput input,
                         BindingResult errors, Model model, RedirectAttributes flash) {
        if (!rivalries.existsById(id)) {
            throw new NotFound("Rivalry " + id);
        }
        if (input.getName() != null && rivalries.existsByNameIgnoreCaseAndIdNot(input.getName().trim(), id)) {
            errors.rejectValue("name", "duplicate", "A rivalry with this name already exists");
        }
        if (errors.hasErrors()) {
            return formView(model, id);
        }
        service.save(id, input.trimmedName(), input.getIntensity(), input.trimmedDescription(), input.getTeamIds());
        flash.addFlashAttribute("message", "Rivalry updated.");
        return "redirect:/rivalries";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes flash) {
        service.delete(id);
        flash.addFlashAttribute("message", "Rivalry deleted.");
        return "redirect:/rivalries";
    }

    private String formView(Model model, Long id) {
        model.addAttribute("rivalryId", id);
        model.addAttribute("allTeams", teams.findAllByDeletedAtIsNullOrderByNameAsc());
        return "rivalries/form";
    }
}
